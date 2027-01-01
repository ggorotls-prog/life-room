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
/* 채팅방 알림은 카톡처럼(2026-12-31 룡): 방 이름, 보낸 사람과 글, 사진, 「답장」·「읽음」. 그림만 병아리.
   알림 회사를 거쳐 오는 것에는 글·사진이 없다. 신호를 받은 뒤 이 폰이 서버에서 직접 읽는다. 못 읽으면 위의 병아리 말로 띄운다.
   같은 방 글은 알림 하나(tag room-방번호)에 새것부터 모은다. 아이폰은 사진과 단추가 안 되어 글만 */
const SB = 'https://trlnatdkebjvgiqneulv.supabase.co', SK = 'sb_publishable_BqE1VCDg50oi9zCflCjMuw_wYF55CTj';
async function ask(path, body) {
  const s = await self.registration.pushManager.getSubscription(), k = s && s.toJSON().keys; if (!k || !k.auth) throw new Error('sub');
  const fn = path === 'photo', c = new AbortController(), t = setTimeout(() => c.abort(), 8000);
  try {
    const r = await fetch(SB + (fn ? '/functions/v1/life-photo' : '/rest/v1/rpc/' + path), { method: 'POST', signal: c.signal, headers: { apikey: SK, 'Content-Type': 'application/json', ...(fn ? {} : { Authorization: 'Bearer ' + SK }) },
      body: JSON.stringify(fn ? { action: 'push', endpoint: s.endpoint, auth: k.auth, ...body } : { p_endpoint: s.endpoint, p_auth: k.auth, ...body }) });
    if (!r.ok) throw new Error('http ' + r.status);
    return await r.json();
  } finally { clearTimeout(t); }
}
const cut = (t, n) => { const a = [...String(t || '').replace(/\s+/g, ' ').trim()]; return a.length > n ? a.slice(0, n).join('') + '…' : a.join(''); };
const say = (x, n) => `${x.who}: ` + (x.k === 'm' ? (x.card ? '📰 카드뉴스를 보냈어요' : cut(x.body, n)) : (x.what === '운동' ? '🏃 운동했어요' : `🥗 ${x.what}을 올렸어요`) + (x.note ? ' · ' + cut(x.note, n) : ''));
async function room(g) {
  const v = await ask('life_push_room', { p_group: g });
  if (!v || !v.rows || !v.rows.length) return { none: true };
  const o = { body: v.rows.map((x, i) => say(x, i ? 60 : 300)).join('\n') + (v.n > v.rows.length ? `\n그 전 글 ${v.n - v.rows.length}개 더` : ''), tag: 'room-' + g, renotify: true, icon: 'chick-256.png', badge: 'chick-badge.png', data: { url: './?chat=' + g, g, at: v.at } };
  if (!APPLE) {
    o.actions = [{ action: 'reply', type: 'text', title: '답장', placeholder: '메시지 쓰기' }, { action: 'read', title: '읽음' }];
    if (v.rows[0].ph) try { const p = await ask('photo', { group: g, id: v.rows[0].ph }); if (p && p.url) o.image = p.url; } catch (x) {} /* 사진을 못 받아도 글은 띄운다 */
  }
  return { title: v.name, o };
}
const line = {}; /* 방마다 차례로: 사진을 기다리던 앞 알림이 뒤 알림을 덮지 않게 */
function onPush(d) {
  const g = (/[?&]chat=(\d+)/.exec(d.url || '') || [])[1]; if (!g) return pushed(d);
  return line[g] = (line[g] || Promise.resolve()).catch(() => {}).then(() => pushed(d));
}
async function pushed(d) {
  const m = /^(chat|post)-/.test(d.tag || '') && /[?&]chat=(\d+)/.exec(d.url || '');
  if (m && Date.now() >= Date.parse('2027-01-08T00:00:00+09:00')) try { /* 안내에 적은 시행일 전에는 전처럼(2027-01-01 알림, 7일 뒤) */
    const v = await room(+m[1]);
    if (!v.none) return self.registration.showNotification(v.title, v.o);
    /* 채팅방을 보고 있어 이미 읽었으면 띄우지 않는다(아이폰은 안 띄우면 알림이 끊길 수 있어 띄운다) */
    if (!APPLE && (await self.clients.matchAll({ type: 'window' })).some(c => c.visibilityState === 'visible')) return;
  } catch (x) {}
  return show(d);
}
async function onAct(e) {
  const n = e.notification, d = n.data || {}, txt = (e.reply || '').trim();
  if (e.action === 'reply') {
    const key = crypto.randomUUID(), send = () => ask('life_push_reply', { p_group: d.g, p_body: txt, p_key: key }), no = x => /^http 4/.test(x.message); /* no = 서버가 안 받음(글이 김·나간 방) */
    try { await send().catch(x => { if (no(x)) throw x; return send(); }); } /* 답을 못 들었으면 같은 열쇠로 한 번 더. 이미 저장됐으면 서버가 또 넣지 않는다 */
    catch (x) { /* 글과 열쇠를 알림에 남긴다. 누르면 채팅방 글 칸에 다시 들어간다(index.html backReply) */
      await self.registration.showNotification(no(x) ? '답장을 못 보냈어요' : '답장이 갔는지 확인하지 못했어요', { body: '누르면 쓴 글이 채팅방 글 칸에 들어가요.\n' + cut(txt, 300), tag: 'reply-' + key, icon: 'chick-256.png', badge: 'chick-badge.png', data: { url: d.url, g: d.g, txt, key } }); n.close(); return;
    }
  }
  n.close();
  if (d.at) await ask('life_push_read', { p_group: d.g, p_at: d.at }).catch(() => {});
}
self.addEventListener('push', e => {
  let d = {};
  try { d = e.data ? e.data.json() : {}; } catch (x) { d = { title: e.data ? e.data.text() : '건강 기록' }; }
  /* 식사 알림은 1시간 전 것을 안 지웠어도 1시간 뒤 것이 다시 울린다(2026-12-31) */
  e.waitUntil(onPush(d));
});
function show(d) {
  const c = chick(d);
  return self.registration.showNotification(c ? (APPLE ? '🐥 ' : '') + c[0] : d.title || '건강 기록', {
    body: c ? c[1] : d.body || '', tag: d.tag || undefined, renotify: /^meal-/.test(d.tag || ''), icon: c ? 'chick-256.png' : 'icon-192.png', badge: 'chick-badge.png', data: { url: d.url || './' }
  });
}
self.addEventListener('notificationclick', e => {
  if (e.action === 'read' || (e.action === 'reply' && (e.reply || '').trim())) { e.waitUntil(onAct(e)); return; }
  if (!(e.notification.data || {}).txt) e.notification.close(); /* 못 보낸 답장은 채팅방이 글을 받은 뒤 닫는다 */
  const url = new URL((e.notification.data && e.notification.data.url) || './', self.registration.scope).href;
  e.waitUntil((async () => {
    const list = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
    for (const c of list) {
      if (c.url.startsWith(self.registration.scope)) { await c.focus(); c.postMessage({ open: url }); return; }
    }
    await self.clients.openWindow(url);
  })());
});
