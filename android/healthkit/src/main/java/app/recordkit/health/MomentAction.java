package app.recordkit.health;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

// 알림 버튼: 끼니 사진 [올리기]·[아니요], 운동 [적기]·[아니요], 기상 알람 [끄기]. 앱을 열지 않고 바로 저장한다.
// 폰을 다시 켜거나 앱이 업데이트되면 사진 지켜보기·운동 살피기·기상 알람을 다시 건다.
public class MomentAction extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        Context c = ctx.getApplicationContext();
        String a = intent.getAction() == null ? "" : intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            Moments.schedule(c);
            WakeAlarm.rearm(c);
            return;
        }
        int nid = intent.getIntExtra("nid", 0);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (a.endsWith(".alarm_off")) { WakeAlarm.stop(c, 0); return; }
        if (a.endsWith(".cheer")) { cheer(c, intent, nm, nid); return; } // 한마디가 비면 알림을 남겨 다시 적게 한다
        if (nid != 0) nm.cancel(nid);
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
                    String photo;
                    try { photo = Moments.shrink(c, Uri.parse(data)); }
                    catch (Exception e) { Moments.info(c, "사진을 읽지 못했어요. 앱에서 올려 주세요", false); return; }
                    String err = Moments.post(c, "diet", photo, slot, null);
                    if (err == null) {
                        String meals = Moments.p(c).getString("m_meals", "");
                        if (Moments.today().equals(Moments.p(c).getString("m_meals_day", ""))) Moments.setMeals(c, Moments.today(), meals.isEmpty() ? slot : meals + "," + slot);
                        else Moments.setMeals(c, Moments.today(), slot);
                    }
                    Moments.info(c, err == null ? name + " 사진 올렸어요 🥗" : err, err == null);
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

    /** 조원 글 알림의 「👏 응원 한마디」(2026-11-25 룡). 서버 life_cheer는 빈 한마디를 받지 않는다 */
    private void cheer(Context c, Intent intent, NotificationManager nm, int nid) {
        String msg = typed(intent);
        String who = intent.getStringExtra("who");
        long post = intent.getLongExtra("post", 0);
        if (msg.isEmpty() || post == 0) { Moments.info(c, "응원 한마디를 적어 주세요", false); return; }
        if (nid != 0) nm.cancel(nid);
        if (msg.codePointCount(0, msg.length()) > 100) msg = msg.substring(0, msg.offsetByCodePoints(0, 100));
        String token = Moments.p(c).getString("m_token", null);
        if (token == null) { Moments.lost(c, "응원을 보내려면 앱에서 다시 로그인해 주세요", msg); return; }
        final String m = msg;
        PendingResult pr = goAsync();
        new Thread(() -> {
            try {
                String res = Moments.call("life_cheer", new org.json.JSONObject().put("p_token", token).put("p_post", post).put("p_msg", m));
                if (res != null) Moments.info(c, (who == null ? "" : who + "님께 ") + "응원을 보냈어요 👏", true);
                else Moments.lost(c, "응원을 못 보냈어요. 앱을 열고 다시 보내 주세요", m);
            } catch (Exception e) {
                Moments.lost(c, "응원을 못 보냈어요. 앱을 열고 다시 보내 주세요", m);
            } finally { pr.finish(); }
        }).start();
    }
}
