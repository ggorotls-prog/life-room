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
        if (nid != 0) nm.cancel(nid);
        // 「👏 응원 한마디」는 뺐다(2027-01-01 룡). 업데이트 전에 떠 있던 알림에서 적은 글만 말없이 사라지지 않게 돌려준다
        if (a.endsWith(".cheer")) { String t = typed(intent); if (!t.isEmpty()) Moments.lost(c, "응원은 이제 채팅방에서 글을 길게 눌러 보내요", t); return; }
        if (a.endsWith(".meal_no") || a.endsWith(".ex_no")) return;
        // 어제 뜬 알림을 오늘 누르면 오늘 기록이 되지 않게 한다(2026-12-23 점검). 하루 경계는 새벽 4시
        String day = intent.getStringExtra("day"), typed = typed(intent);
        if (day != null && !day.equals(Moments.today())) {
            String why = "지난 날 알림이에요. 앱에서 그날 칸에 적어 주세요";
            if (typed.isEmpty()) Moments.info(c, why, false); else Moments.lost(c, why, typed);
            return;
        }
        String data = intent.getStringExtra("data"), slot = intent.getStringExtra("slot");
        PendingResult pr = goAsync();
        new Thread(() -> {
            try {
                if (a.endsWith(".meal_up")) {
                    String name = "breakfast".equals(slot) ? "아침" : "lunch".equals(slot) ? "점심" : "저녁";
                    // 업데이트 전에 떠 있던 알림의 「올리기」는 글이 없다. 사진만 올리지 않는다(2027-01-01 룡)
                    if (typed.isEmpty()) { Moments.info(c, "드신 것도 적어야 올라가요. 앱에서 올려 주세요", false); return; }
                    String note = typed.length() > 60 ? typed.substring(0, 60) : typed, photo;
                    try { photo = Moments.shrink(c, Uri.parse(data)); }
                    catch (Exception e) { Moments.lost(c, "사진을 읽지 못했어요. 앱에서 올려 주세요", typed); return; }
                    String err = Moments.post(c, "diet", photo, slot, note);
                    if (err == null) {
                        String meals = Moments.p(c).getString("m_meals", "");
                        if (Moments.today().equals(Moments.p(c).getString("m_meals_day", ""))) Moments.setMeals(c, Moments.today(), meals.isEmpty() ? slot : meals + "," + slot);
                        else Moments.setMeals(c, Moments.today(), slot);
                    }
                    if (err == null) Moments.info(c, name + " 사진과 「" + note + "」 올렸어요 🥗", true); else Moments.lost(c, err, typed);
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
            } finally { pr.finish(); }
        }).start();
    }

    /** 알림의 글 칸에 적은 말(없으면 빈 글) */
    private static String typed(Intent intent) {
        android.os.Bundle r = android.app.RemoteInput.getResultsFromIntent(intent);
        CharSequence t = r == null ? null : r.getCharSequence("text");
        return t == null ? "" : t.toString().trim();
    }
}
