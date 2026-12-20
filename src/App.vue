<script setup>
// Landing page for Hansha. The page is static markup; the live preview below
// (rotating reflections, Only one / All / Custom demo) runs once it is mounted.
import { onMounted, onBeforeUnmount } from 'vue'

const intervals = []
const timers = { current: () => null }

onMounted(() => {

  const reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;
  const $ = (id) => document.getElementById(id);

  const tick = () => {
    const d = new Date();
    $("clock").textContent = d.toLocaleTimeString([], { hour: "numeric", minute: "2-digit" }).replace(/\s?[AP]M/i, "");
    $("date").textContent = d.toLocaleDateString([], { weekday: "long", day: "numeric", month: "long" });
  };
  tick(); intervals.push(setInterval(tick, 30000));

  const LABEL = { BIBLE: "Bible", QURAN: "Qur'an", QUOTE: "Quote", ADAGE: "Proverb" };
  const pool = [
    { kind: "QURAN", text: "Indeed, with hardship comes ease.", src: "Ash-Sharh 94:6", ar: "إِنَّ مَعَ ٱلْعُسْرِ يُسْرًۭا" },
    { kind: "BIBLE", text: "Come to me, all you who labor and are heavily burdened, and I will give you rest.", src: "Matthew 11:28" },
    { kind: "ADAGE", text: "However long the night, the dawn will break.", src: "African proverb" },
    { kind: "QUOTE", text: "In the depth of winter, I finally learned that there was within me an invincible summer.", src: "Albert Camus" },
    { kind: "QURAN", text: "And He is with you wherever you are.", src: "Al-Hadid 57:4", ar: "وَهُوَ مَعَكُمْ أَيْنَ مَا كُنتُمْ" },
    { kind: "BIBLE", text: "The LORD is my shepherd; I shall lack nothing.", src: "Psalms 23:1" },
    { kind: "ADAGE", text: "Trust in God, but tie your camel.", src: "Arabic proverb" },
    { kind: "QUOTE", text: "What we think, we become.", src: "Buddha" },
  ];

  // add live content from the same open APIs the app uses
  const getJSON = (u) => fetch(u).then((r) => (r.ok ? r.json() : Promise.reject(r.status)));
  const add = (x) => { if (x && x.text.length < 170 && !pool.some((p) => p.text === x.text)) pool.push(x); };
  for (let i = 0; i < 3; i++) {
    getJSON("https://bible-api.com/data/web/random").then((d) => {
      const v = d.random_verse;
      add({ kind: "BIBLE", text: v.text.trim().replace(/\s+/g, " "), src: `${v.book} ${v.chapter}:${v.verse}` });
    }).catch(() => {});
    const n = 1 + Math.floor(Math.random() * 6236);
    getJSON(`https://api.alquran.cloud/v1/ayah/${n}/editions/quran-uthmani,en.sahih`).then((d) => {
      const [ar, en] = d.data;
      add({ kind: "QURAN", text: en.text, src: `${en.surah.englishName} ${en.surah.number}:${en.numberInSurah}`, ar: ar.text.length < 120 ? ar.text : null });
    }).catch(() => {});
  }
  getJSON("https://dummyjson.com/quotes/random/6").then((qs) => qs.forEach((q) => add({ kind: "QUOTE", text: q.quote, src: q.author }))).catch(() => {});

  // Only one / All / Custom
  const chips = [...document.querySelectorAll(".chips button")];
  const ALL = chips.map((b) => b.dataset.kind);
  let mode = "all", selected = new Set(ALL);
  const active = () => mode === "all" ? new Set(ALL) : mode === "one" ? new Set([[...selected][0]]) : selected;
  const render = () => {
    const a = active();
    chips.forEach((b) => { b.setAttribute("aria-pressed", a.has(b.dataset.kind)); b.disabled = mode === "all"; });
  };
  document.querySelectorAll('input[name="mode"]').forEach((r) => r.addEventListener("change", () => {
    mode = r.value;
    if (mode === "one") selected = new Set([[...selected][0] || "BIBLE"]);
    render(); next();
  }));
  chips.forEach((b) => b.addEventListener("click", () => {
    const k = b.dataset.kind;
    if (mode === "one") selected = new Set([k]);
    else if (mode === "custom") { if (selected.has(k) && selected.size > 1) selected.delete(k); else selected.add(k); }
    render(); next();
  }));
  render();

  // rotation: words rise in on the page, the phone card crossfades
  const PERIOD = 13000;
  const q = $("l-txt");
  let i = 1, timer, first = true;
  const words = (text) => {
    q.replaceChildren(...text.split(" ").flatMap((w, n) => {
      const s = document.createElement("span");
      s.className = "w"; s.textContent = w; s.style.transitionDelay = `${n * 45}ms`;
      return [s, document.createTextNode(" ")];
    }));
  };
  const runBar = (el) => {
    el.style.transition = "none"; el.style.width = "0";
    if (reduce) return;
    void el.offsetWidth;
    el.style.transition = `width ${PERIOD}ms linear`; el.style.width = "100%";
  };
  const show = (x) => {
    const text = x.kind === "QUOTE" ? `“${x.text}”` : x.text;
    $("l-kind").textContent = LABEL[x.kind];
    $("l-ar").textContent = x.ar || ""; $("l-ar").hidden = !x.ar;
    $("l-src").textContent = x.src;
    words(text);
    q.classList.remove("leave", "in");
    void q.offsetWidth; // commit the hidden state so the words animate in
    q.classList.add("in");
    $("c-k").textContent = LABEL[x.kind];
    $("c-a").textContent = x.ar || ""; $("c-a").hidden = !x.ar;
    $("c-t").textContent = text;
    $("c-s").textContent = x.src;
    $("c-bd").classList.remove("out");
  };
  function next() {
    clearTimeout(timer);
    const a = active();
    const list = pool.filter((p) => a.has(p.kind));
    if (list.length) {
      const x = list[i++ % list.length];
      if (reduce || first) { show(x); }
      else {
        q.classList.add("leave");
        $("c-bd").classList.add("out");
        setTimeout(() => show(x), 380);
      }
      first = false;
    }
    runBar($("l-bar")); runBar($("c-bar"));
    timer = setTimeout(next, PERIOD); timers.current = () => timer;
  }
  words(q.textContent); q.classList.add("in");
  runBar($("l-bar")); runBar($("c-bar"));
  timer = setTimeout(next, PERIOD); timers.current = () => timer;

  fetch("/downloads/hansha.apk", { method: "HEAD" }).then((r) => {
    const len = +r.headers.get("content-length");
    if (r.ok && len) $("apk-meta").textContent = `Free · ${(len / 1048576).toFixed(1)} MB · Android 8 or newer`;
  }).catch(() => {});

})

onBeforeUnmount(() => {
  intervals.forEach(clearInterval)
  clearTimeout(timers.current())
})
</script>

<template>
<div class="wrap">
  <nav aria-label="Main">
    <a class="brand" href="#">
      <svg viewBox="0 0 108 108" aria-hidden="true"><rect width="108" height="108" rx="28" fill="#000"/><path fill="#7fb79a" d="M54 28a15 15 0 1 0 11 26 12 12 0 1 1-11-26z"/><path fill="none" stroke="#fff" stroke-width="3.5" stroke-linejoin="round" d="M30 70q12-6 24 0 12-6 24 0v11q-12-6-24 0-12-6-24 0z"/></svg>
      Hansha
    </a>
    <ul>
      <li><a href="#how">How it works</a></li>
      <li><a href="#sources">Sources</a></li>
      <li><a href="#faq">Questions</a></li>
    </ul>
    <a class="nav-dl" href="/downloads/hansha.apk" download>Get the app</a>
  </nav>

  <header class="hero">
    <div>
      <h1><strong>Hansha</strong> puts a Bible verse, a Qur'an ayah, a quote or a proverb on your Android home screen, and turns to a new one every two minutes.</h1>

      <div class="live" aria-live="polite">
        <div class="kind" id="l-kind">Qur'an</div>
        <p class="ar" id="l-ar" lang="ar">إِنَّ مَعَ ٱلْعُسْرِ يُسْرًۭا</p>
        <blockquote id="l-txt" class="in">Indeed, with hardship comes ease.</blockquote>
        <cite id="l-src">Ash-Sharh 94:6</cite>
        <div class="timer" aria-hidden="true"><b id="l-bar"></b></div>
      </div>

      <div class="cta">
        <a class="btn" href="/downloads/hansha.apk" download>
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 4v11m0 0-4.5-4.5M12 15l4.5-4.5M5 20h14"/></svg>
          Download for Android
        </a>
        <small id="apk-meta">Free · Android 8 or newer</small>
      </div>
    </div>

    <div class="stage">
      <div class="phone" role="img" aria-label="The Hansha card on a phone home screen">
        <div class="screen">
          <div class="clock" id="clock">6:12</div>
          <div class="date" id="date">Monday, 14 December</div>
          <div class="card">
            <div class="bd" id="c-bd">
              <div class="k" id="c-k">Qur'an</div>
              <div class="a" id="c-a" lang="ar">إِنَّ مَعَ ٱلْعُسْرِ يُسْرًۭا</div>
              <div class="t" id="c-t">Indeed, with hardship comes ease.</div>
              <div class="s" id="c-s">Ash-Sharh 94:6</div>
            </div>
            <div class="bar"><b id="c-bar"></b></div>
          </div>
          <div class="icons" aria-hidden="true"><span></span><span></span><span></span><span></span><span></span><span></span><span></span><span></span></div>
        </div>
      </div>

      <div class="picker">
        <div class="seg" role="radiogroup" aria-label="Which reflections to show">
          <label><input type="radio" name="mode" value="one">Only one</label>
          <label><input type="radio" name="mode" value="all" checked>All</label>
          <label><input type="radio" name="mode" value="custom">Custom</label>
        </div>
        <div class="chips">
          <button type="button" data-kind="BIBLE">Bible</button>
          <button type="button" data-kind="QURAN">Qur'an</button>
          <button type="button" data-kind="QUOTE">Quotes</button>
          <button type="button" data-kind="ADAGE">Proverbs</button>
        </div>
        <p>Try the settings. This preview turns every 13 seconds; on your phone it's every 2 minutes.</p>
      </div>
    </div>
  </header>
</div>

<main>
  <section id="how">
    <div class="wrap">
      <div class="head">
        <h2>Set it once. Then just look.</h2>
        <p>No account, no feed, no notifications. The card sits on your home screen and changes while you go about your day.</p>
      </div>
      <ol class="steps">
        <li>
          <h3>Install the APK</h3>
          <p>Download the file on your phone and open it. If Android asks, allow your browser to install apps.</p>
        </li>
        <li>
          <h3>Choose your reflections</h3>
          <p>Pick only one kind, all four, or your own mix of Bible verses, Qur'an ayat, quotes and proverbs.</p>
        </li>
        <li>
          <h3>Add the card</h3>
          <p>Tap “Add card to home screen” and resize it to fit. It turns to a new reflection every two minutes.</p>
        </li>
      </ol>
    </div>
  </section>

  <section id="sources">
    <div class="wrap">
      <div class="head">
        <h2>Where the words come from</h2>
        <p>Open, free sources, refreshed a few times a day. Saved reflections keep the card going when you're offline.</p>
      </div>
      <ul class="src">
        <li>
          <h3>Bible</h3>
          <q>Be still, and know that I am God.</q>
          <p>Random verses from the World English Bible, a public-domain translation, via bible-api.com.</p>
        </li>
        <li>
          <h3>Qur'an</h3>
          <q>So remember Me; I will remember you.</q>
          <p>All 6,236 ayat in Uthmani Arabic with the Saheeh International translation, via AlQuran Cloud. The Arabic can be hidden.</p>
        </li>
        <li>
          <h3>Quotes</h3>
          <q>What we think, we become.</q>
          <p>Thousands of quotes from writers, thinkers and leaders, from Quotable, ZenQuotes and DummyJSON.</p>
        </li>
        <li>
          <h3>Proverbs</h3>
          <q>The river that forgets its source will dry up.</q>
          <p>Adages from Yoruba, Arabic, Chinese, Japanese and other traditions, in our own growing collection.</p>
        </li>
      </ul>
    </div>
  </section>

  <section id="faq">
    <div class="wrap faq">
      <div class="head" style="grid-template-columns:1fr"><h2>Questions</h2></div>
      <details>
        <summary>Why an APK and not the Play Store?</summary>
        <p>Hansha is shared directly for now. Android asks once whether your browser may install apps; you can turn that off again afterwards.</p>
      </details>
      <details>
        <summary>Will it drain my battery?</summary>
        <p>No. Your launcher turns the card itself, so the app doesn't wake your phone every two minutes. It goes online only a few times a day for fresh reflections.</p>
      </details>
      <details>
        <summary>Does it work offline?</summary>
        <p>Yes. The card cycles through the reflections it last fetched, and falls back to a built-in set if it has never been online.</p>
      </details>
      <details>
        <summary>What do you collect about me?</summary>
        <p>Nothing. There's no account and no tracking. Your choices stay on your phone.</p>
      </details>
      <details>
        <summary>Is there an iPhone version?</summary>
        <p>Not yet. Hansha is Android only for now.</p>
      </details>
    </div>
  </section>
</main>

<div class="end">
  <div class="wrap">
    <h2>Give your home screen something worth reading.</h2>
    <div class="cta">
      <a class="btn" href="/downloads/hansha.apk" download>
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 4v11m0 0-4.5-4.5M12 15l4.5-4.5M5 20h14"/></svg>
        Download for Android
      </a>
      <small>Free · Android 8 or newer</small>
    </div>
    <footer>
      <span>Hansha</span>
      <span>Scripture and quotes from bible-api.com, AlQuran Cloud, Quotable, ZenQuotes and DummyJSON.</span>
    </footer>
  </div>
</div>
</template>
