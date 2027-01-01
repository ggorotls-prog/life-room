package app.recordkit.health;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

// 알림 버튼: 끼니 사진 [적고 올리기]·[아니요], 운동 [적기]·[아니요]. 앱을 열지 않고 바로 저장한다.
// 폰을 다시 켜거나 앱이 업데이트되면 사진 지켜보기·운동 살피기를 다시 건다.
public class MomentAction extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        Context c = ctx.getApplicationContext();
        String a = intent.getAction() == null ? "" : intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            Moments.schedule(c);
            return;
        }
        int nid = intent.getIntExtra("nid", 0);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        // 글 칸으로 답한 알림은 바로 지우면 단추와 함께 남는 폰이 있다. 단추 없는 「올리는 중」으로 덮고, 끝나면 지운다(같은 사진이 두 번 올라가지 않게)
        boolean wrote = nid != 0 && !typed(intent).isEmpty() && (a.endsWith(".meal_up") || a.endsWith(".meal_text"));
        if (wrote) Moments.busy(c, nid); else if (nid != 0) nm.cancel(nid);
        // 「👏 응원 한마디」는 뺐다(2027-01-01 룡). 업데이트 전에 떠 있던 알림에서 적은 글만 말없이 사라지지 않게 돌려준다
        if (a.endsWith(".cheer")) { String t = typed(intent); if (!t.isEmpty()) Moments.lost(c, "응원은 이제 채팅방에서 글을 길게 눌러 보내요", t); return; }
        if (a.endsWith(".meal_no") || a.endsWith(".ex_no")) return;
        // 어제 뜬 알림을 오늘 누르면 오늘 기록이 되지 않게 한다(2026-12-23 점검). 하루 경계는 새벽 4시
        String day = intent.getStringExtra("day"), typed = typed(intent);
        if (day != null && !day.equals(Moments.today())) {
            String why = "지난 날 알림이에요. 앱에서 그날 칸에 적어 주세요";
            if (typed.isEmpty()) Moments.info(c, why, false); else Moments.lost(c, why, typed);
            if (wrote) nm.cancel(nid);
            return;
        }
        String data = intent.getStringExtra("data"), slot = intent.getStringExtra("slot");
        PendingResult pr = goAsync();
        new Thread(() -> {
            try {
                if (a.endsWith(".meal_up")) {
                    String name = "breakfast".equals(slot) ? "아침" : "lunch".equals(slot) ? "점심" : "저녁";
                    // 업데이트 전에 떠 있던 알림의 「올리기」는 글이 없다. 사진만 올리지 않는다(2027-01-01 룡)
                    if (typed.isEmpty()) { Moments.info(c, "뭘 드셨는지도 적어야 올라가요. 앱에서 적고 올려 주세요", false); return; }
                    String note = typed.length() > 60 ? typed.substring(0, 60) : typed, photo;
                    try { photo = Moments.shrink(c, Uri.parse(data)); }
                    catch (Exception e) { Moments.lost(c, "사진을 불러오지 못했어요. 앱에서 올려 주세요", typed); return; }
                    String err = Moments.post(c, "diet", photo, slot, note);
                    if (err == null) {
                        String meals = Moments.p(c).getString("m_meals", "");
                        if (Moments.today().equals(Moments.p(c).getString("m_meals_day", ""))) Moments.setMeals(c, Moments.today(), meals.isEmpty() ? slot : meals + "," + slot);
                        else Moments.setMeals(c, Moments.today(), slot);
                    }
                    if (err == null) Moments.info(c, name + " 사진을 올렸어요 (" + note + ") 🥗", true); else Moments.lost(c, err, typed);
                } else if (a.endsWith(".meal_text")) {
                    // 끼니 시간 알림에서 바로 적은 글(2026-11-20)
                    if (typed.isEmpty()) return;
                    String note = typed.length() > 60 ? typed.substring(0, 60) : typed;
                    String name = "breakfast".equals(slot) ? "아침" : "lunch".equals(slot) ? "점심" : "저녁";
                    String err = Moments.post(c, "diet", null, slot, note);
                    if (err == null) {
                        String meals = Moments.p(c).getString("m_meals", "");
                        if (Moments.today().equals(Moments.p(c).getString("m_meals_day", ""))) Moments.setMeals(c, Moments.today(), meals.isEmpty() ? slot : meals + "," + slot);
                        else Moments.setMeals(c, Moments.today(), slot);
                    }
                    if (err == null) Moments.info(c, name + " 「" + note + "」 적었어요 🥗", true); else Moments.lost(c, err, typed);
                } else if (a.endsWith(".ex_up")) {
                    String err = Moments.post(c, "exercise", null, null, data);
                    Moments.info(c, err == null ? "「" + data + "」 적었어요 💪" : err, err == null);
                }
            } finally { if (wrote) nm.cancel(nid); pr.finish(); }
        }).start();
    }

    /** 알림의 글 칸에 적은 말(없으면 빈 글) */
    private static String typed(Intent intent) {
        android.os.Bundle r = android.app.RemoteInput.getResultsFromIntent(intent);
        CharSequence t = r == null ? null : r.getCharSequence("text");
        return t == null ? "" : t.toString().trim();
    }
}
