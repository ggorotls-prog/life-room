/* 건강 기록 사이트 알림(2026-11-25 룡 「아이폰도 동일하게」). 서버(life-push)가 보낸 알림을 띄우고, 누르면 그 화면을 연다.
   화면 파일은 저장해 두지 않는다(늘 새 판을 받는다) */
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
/* 알림은 힘내 병아리가 말한다(2026-12-31 룡 「알람은 병아리 표시로 병아리가 말하는 걸로」). 누구에게 언제 무엇을 보낼지는 서버(life_push_jobs)가 정하고 여기서는 말투와 그림만 바꾼다.
   셀체인지는 자기 sw.js가 따로 있어 그대로다. 룡 앱은 같은 말을 healthkit(DayReminder·Moments)이 한다: 말을 고치면 두 곳을 같이 고친다.
   아이폰은 알림 그림을 바꿀 수 없어(늘 앱 아이콘) 글 앞에 🐥를 붙인다 */
const APPLE = /iPhone|iPad|Macintosh/.test(navigator.userAgent) && !/Chrom/.test(navigator.userAgent);
function chick(d) {
  const g = d.tag || '', t = (d.title || '').replace(/^(💬|👏)\s*/, ''), rec = w => w === '운동' ? '운동 기록' : w; let m;
  if (g === 'day') return /^좋은 아침/.test(t) ? ['잘 주무셨어요?', '일어난 시간부터 적어 주세요. 오늘도 힘내요!'] : ['오늘도 수고하셨어요!', '주무시기 전에 「잘게요」를 눌러 주세요.'];
  if (/^meal-/.test(g)) return /^곧 /.test(t) ? [t + '!', '드시기 전에 사진 한 장 찍어 주세요.'] : [t, '사진이나 글 한 줄 남겨 주세요.'];
  if (/^post-/.test(g) && (m = t.match(/^(.+님)이 (.+)을 올렸어요$/))) return [`${m[1]}이 ${rec(m[2])}을 올리셨어요!`, /[?&]chat=/.test(d.url || '') ? '저랑 같이 응원해요. 한마디 남겨 주세요.' : '오늘 내 기록도 남겨 볼까요?'];
  if (/^chat-/.test(g) && (m = t.match(/^(.+님)이 메시지를 보냈어요$/))) return [m[1] + '이 채팅방에 글을 남기셨어요!', '제가 얼른 전하러 왔어요. 눌러서 읽어 보세요.'];
  if (/^cheer-/.test(g) && (m = t.match(/^(.+님)이 내 (.+) 기록을 응원했어요$/))) return [m[1] + '이 응원해 주셨어요!', rec(m[2]) + '에 뭐라고 남기셨는지 같이 봐요.'];
  if (/^(post|chat|cheer)-/.test(g)) return [d.title, d.body || '']; /* 서버 글이 바뀌어 못 알아들으면 온 글 그대로 */
  return null; /* 캠프·카톡 점수 알림은 그대로 */
}
self.addEventListener('push', e => {
  let d = {};
  try { d = e.data ? e.data.json() : {}; } catch (x) { d = { title: e.data ? e.data.text() : '건강 기록' }; }
  /* 식사 알림은 1시간 전 것을 안 지웠어도 1시간 뒤 것이 다시 울린다(2026-12-31) */
  const c = chick(d);
  e.waitUntil(self.registration.showNotification(c ? (APPLE ? '🐥 ' : '') + c[0] : d.title || '건강 기록', {
    body: c ? c[1] : d.body || '', tag: d.tag || undefined, renotify: /^meal-/.test(d.tag || ''), icon: c ? 'chick-256.png' : 'icon-192.png', badge: 'chick-badge.png', data: { url: d.url || './' }
  }));
});
self.addEventListener('notificationclick', e => {
  e.notification.close();
  const url = new URL((e.notification.data && e.notification.data.url) || './', self.registration.scope).href;
  e.waitUntil((async () => {
    const list = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
    for (const c of list) {
      if (c.url.startsWith(self.registration.scope)) { await c.focus(); c.postMessage({ open: url }); return; }
    }
    await self.clients.openWindow(url);
  })());
});
