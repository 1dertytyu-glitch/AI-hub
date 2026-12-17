(function () {
  "use strict";

  const STORAGE_CUSTOM = "aihub_custom_v1";
  const STORAGE_FAVS = "aihub_favs_v1";
  const STORAGE_RECENT = "aihub_recent_v1";

  const DEFAULT_AIS = [
    // Чат и LLM
    { id: "chatgpt", name: "ChatGPT", url: "https://chatgpt.com", cat: "Чат и LLM", desc: "Универсальный чат OpenAI", badge: "Лимит/день", tags: "openai gpt текст" },
    { id: "gemini", name: "Gemini", url: "https://gemini.google.com", cat: "Чат и LLM", desc: "ИИ-ассистент от Google", badge: "OAuth→↗", tags: "google текст фото" },
    { id: "claude", name: "Claude", url: "https://claude.ai", cat: "Чат и LLM", desc: "Сильный код и длинные тексты", badge: "Лимит/день", tags: "anthropic код текст" },
    { id: "deepseek", name: "DeepSeek", url: "https://chat.deepseek.com", cat: "Чат и LLM", desc: "Мощные R1/V3 модели бесплатно", badge: "Бесплатно", free: true, tags: "китай код логика" },
    { id: "qwen", name: "Qwen Chat", url: "https://chat.qwen.ai", cat: "Чат и LLM", desc: "Чат, код, фото и видео Alibaba", badge: "Бесплатно", free: true, tags: "alibaba мультимодальный" },
    { id: "grok", name: "Grok", url: "https://grok.com", cat: "Чат и LLM", desc: "Чат и генерация картинок xAI", badge: "Лимит/день", tags: "xai поиск картинки" },
    { id: "copilot", name: "Copilot", url: "https://copilot.microsoft.com", cat: "Чат и LLM", desc: "Ассистент Microsoft с поиском", badge: "Бесплатно", free: true, tags: "microsoft bing" },
    { id: "lechat", name: "Mistral Le Chat", url: "https://chat.mistral.ai", cat: "Чат и LLM", desc: "Быстрые европейские модели", badge: "Быстрый", free: true, tags: "mistral европа" },
    { id: "huggingchat", name: "HuggingChat", url: "https://huggingface.co/chat", cat: "Чат и LLM", desc: "Открытые модели Llama, Qwen и др.", badge: "Open Source", free: true, tags: "opensource llama" },
    { id: "duckai", name: "Duck.ai", url: "https://duck.ai", cat: "Чат и LLM", desc: "Анонимный чат без регистрации", badge: "Без рег.", free: true, tags: "приватность анонимно" },
    { id: "lmarena", name: "LMArena", url: "https://lmarena.ai", cat: "Чат и LLM", desc: "Тест топовых моделей бок о бок", badge: "Без рег.", free: true, tags: "сравнение бенчмарк" },
    { id: "aistudio", name: "Google AI Studio", url: "https://aistudio.google.com", cat: "Чат и LLM", desc: "Песочница Gemini с большим контекстом", badge: "OAuth→↗", tags: "google api большой контекст" },
    { id: "poe", name: "Poe", url: "https://poe.com", cat: "Чат и LLM", desc: "Агрегатор разных ИИ-ботов", badge: "Очки/день", tags: "агрегатор боты" },
    { id: "openrouter", name: "OpenRouter Chat", url: "https://openrouter.ai/chat", cat: "Чат и LLM", desc: "Сотни моделей (есть free-теги)", badge: "Free модели", tags: "агрегатор api" },
    { id: "groq", name: "GroqChat", url: "https://chat.groq.com", cat: "Чат и LLM", desc: "Сверхбыстрый инференс Llama/Qwen", badge: "Мгновенный", free: true, tags: "быстрый llama" },
    { id: "kimi", name: "Kimi", url: "https://kimi.moonshot.cn", cat: "Чат и LLM", desc: "Огромный контекст и файлы", badge: "Бесплатно", free: true, tags: "файлы pdf китай" },
    { id: "characterai", name: "Character.ai", url: "https://character.ai", cat: "Чат и LLM", desc: "Ролевые ИИ-персонажи", badge: "Бесплатно", free: true, tags: "ролевки персонажи" },
    { id: "gigachat", name: "GigaChat", url: "https://giga.chat", cat: "Чат и LLM", desc: "Русскоязычный ИИ от Сбера", badge: "RU", free: true, tags: "русский сбер" },

    // Поиск и учёба
    { id: "perplexity", name: "Perplexity", url: "https://www.perplexity.ai", cat: "Поиск и учёба", desc: "ИИ-поисковик с источниками", badge: "Без рег.", free: true, tags: "поиск источники" },
    { id: "notebooklm", name: "NotebookLM", url: "https://notebooklm.google.com", cat: "Поиск и учёба", desc: "Анализ PDF/видео и аудиоподкасты", badge: "OAuth→↗", tags: "учёба pdf конспекты" },
    { id: "youcom", name: "You.com", url: "https://you.com", cat: "Поиск и учёба", desc: "Поиск и мультимодельный чат", badge: "Лимит/день", tags: "поиск чат" },
    { id: "phind", name: "Phind", url: "https://www.phind.com", cat: "Поиск и учёба", desc: "Поиск ответов для разработчиков", badge: "Бесплатно", free: true, tags: "код поиск" },
    { id: "consensus", name: "Consensus", url: "https://consensus.app", cat: "Поиск и учёба", desc: "Поиск по научным статьям", badge: "Наука", free: true, tags: "наука статьи учёба" },
    { id: "elicit", name: "Elicit", url: "https://elicit.com", cat: "Поиск и учёба", desc: "Анализ и сводки исследований", badge: "Кредиты", tags: "наука исследования" },
    { id: "exa", name: "Exa Search", url: "https://exa.ai", cat: "Поиск и учёба", desc: "Нейросетевой веб-поиск", badge: "Бесплатно", free: true, tags: "поиск веб" },
    { id: "gamma", name: "Gamma", url: "https://gamma.app", cat: "Поиск и учёба", desc: "Презентации и слайды по тексту", badge: "Кредиты", tags: "презентации слайды" },
    { id: "napkin", name: "Napkin AI", url: "https://www.napkin.ai", cat: "Поиск и учёба", desc: "Схемы и инфографика из текста", badge: "Бесплатно", free: true, tags: "схемы диаграммы" },

    // Картинки
    { id: "leonardo", name: "Leonardo AI", url: "https://app.leonardo.ai", cat: "Картинки", desc: "Ежедневные токены на генерацию", badge: "150/день", free: true, tags: "арт фото" },
    { id: "ideogram", name: "Ideogram", url: "https://ideogram.ai", cat: "Картинки", desc: "Отлично рисует текст и постеры", badge: "Лимит/нед", tags: "текст постер логотип" },
    { id: "recraft", name: "Recraft", url: "https://www.recraft.ai", cat: "Картинки", desc: "Вектор, иконки и дизайн", badge: "Кредиты/день", free: true, tags: "svg вектор дизайн" },
    { id: "bingimg", name: "Microsoft Designer", url: "https://designer.microsoft.com/image-creator", cat: "Картинки", desc: "Бесплатный генератор картинок", badge: "Бесплатно", free: true, tags: "dalle microsoft" },
    { id: "krea", name: "Krea AI", url: "https://www.krea.ai", cat: "Картинки", desc: "Генерация в реальном времени и апскейл", badge: "Лимит/день", tags: "апскейл реалтайм" },
    { id: "playground", name: "Playground", url: "https://playground.com", cat: "Картинки", desc: "Дизайн-шаблоны и генерация", badge: "Лимит/день", tags: "дизайн стикеры" },
    { id: "lexica", name: "Lexica", url: "https://lexica.art", cat: "Картинки", desc: "Галерея промптов и генератор", badge: "Галерея", tags: "промпты арт" },
    { id: "seaart", name: "SeaArt", url: "https://www.seaart.ai", cat: "Картинки", desc: "Множество чекпоинтов и LoRA", badge: "Стамина/день", free: true, tags: "anime sd lora" },
    { id: "tensorart", name: "Tensor.Art", url: "https://tensor.art", cat: "Картинки", desc: "Облачный Stable Diffusion / Flux", badge: "Кредиты/день", free: true, tags: "flux sd lora" },
    { id: "hf_flux", name: "FLUX (HF Space)", url: "https://huggingface.co/spaces/black-forest-labs/FLUX.1-schnell", cat: "Картинки", desc: "Быстрый FLUX.1 Schnell без рег.", badge: "Без рег.", free: true, tags: "flux huggingface" },
    { id: "removebg", name: "Remove.bg", url: "https://www.remove.bg", cat: "Картинки", desc: "Удаление фона с фото в 1 клик", badge: "Без рег.", free: true, tags: "фон вырезать" },
    { id: "upscale", name: "Upscale.media", url: "https://www.upscale.media", cat: "Картинки", desc: "Увеличение разрешения фото", badge: "Бесплатно", free: true, tags: "апскейл качество" },

    // Видео
    { id: "kling", name: "Kling AI", url: "https://klingai.com", cat: "Видео", desc: "Реалистичное видео из текста/фото", badge: "Кредиты/мес", tags: "видео анимация" },
    { id: "hailuo", name: "Hailuo AI", url: "https://hailuoai.video", cat: "Видео", desc: "Видео-генератор от MiniMax", badge: "Кредиты/день", free: true, tags: "minimax видео" },
    { id: "luma", name: "Luma Dream Machine", url: "https://lumalabs.ai/dream-machine", cat: "Видео", desc: "Плавное видео и ключевые кадры", badge: "Лимит/мес", tags: "видео кино" },
    { id: "pika", name: "Pika", url: "https://pika.art", cat: "Видео", desc: "Эффекты и короткие ролики", badge: "Кредиты", tags: "видео эффекты" },
    { id: "pixverse", name: "PixVerse", url: "https://app.pixverse.ai", cat: "Видео", desc: "Быстрая анимация изображений", badge: "Кредиты/день", free: true, tags: "анимация видео" },
    { id: "vidu", name: "Vidu", url: "https://www.vidu.com", cat: "Видео", desc: "Консистентные персонажи в видео", badge: "Кредиты", tags: "видео персонажи" },
    { id: "runway", name: "Runway", url: "https://app.runwayml.com", cat: "Видео", desc: "Проф. ИИ-видеостудия (лучше ПК)", badge: "Триал", tags: "видео студия" },
    { id: "hedra", name: "Hedra", url: "https://www.hedra.com", cat: "Видео", desc: "Говорящие аватары по аудио", badge: "Лимит/день", tags: "липсинк аватар" },

    // Музыка и голос
    { id: "suno", name: "Suno", url: "https://suno.com", cat: "Музыка и голос", desc: "Полноценные песни с вокалом", badge: "50 кр/день", free: true, tags: "музыка песни вокал" },
    { id: "udio", name: "Udio", url: "https://www.udio.com", cat: "Музыка и голос", desc: "Генерация треков высокого качества", badge: "Кредиты/день", free: true, tags: "музыка треки" },
    { id: "riffusion", name: "Riffusion", url: "https://www.riffusion.com", cat: "Музыка и голос", desc: "Быстрое создание песен и битов", badge: "Бесплатно", free: true, tags: "музыка биты" },
    { id: "elevenlabs", name: "ElevenLabs", url: "https://elevenlabs.io", cat: "Музыка и голос", desc: "Лучший синтез речи и озвучка", badge: "10k зн/мес", tags: "озвучка tts голос" },
    { id: "fishaudio", name: "Fish Audio", url: "https://fish.audio", cat: "Музыка и голос", desc: "Клонирование голоса и TTS", badge: "Free лимит", tags: "голос tts клон" },
    { id: "adobepodcast", name: "Adobe Enhance", url: "https://podcast.adobe.com/enhance", cat: "Музыка и голос", desc: "Очистка голоса от шумов", badge: "Бесплатно", free: true, tags: "шумодав аудио" },

    // Код и веб
    { id: "v0", name: "v0.dev", url: "https://v0.dev", cat: "Код и веб", desc: "Генерация UI и веб-приложений", badge: "Лимит/мес", tags: "react ui фронт" },
    { id: "bolt", name: "Bolt.new", url: "https://bolt.new", cat: "Код и веб", desc: "Сборка фуллстек сайтов в браузере", badge: "Токены/день", tags: "сайты код веб" },
    { id: "lovable", name: "Lovable", url: "https://lovable.dev", cat: "Код и веб", desc: "Создание веб-приложений по промпту", badge: "5/день", tags: "сайты стартап" },
    { id: "blackbox", name: "Blackbox AI", url: "https://www.blackbox.ai", cat: "Код и веб", desc: "Чат и автодополнение для кодеров", badge: "Без рег.", free: true, tags: "программирование код" },
    { id: "replit", name: "Replit", url: "https://replit.com", cat: "Код и веб", desc: "Облачная IDE с ИИ-агентом", badge: "Free тариф", tags: "ide код запуск" },

    // 3D и утилиты
    { id: "meshy", name: "Meshy", url: "https://www.meshy.ai", cat: "3D и утилиты", desc: "3D-модели и текстуры по тексту/фото", badge: "200 кр/мес", tags: "3d модели игры" },
    { id: "tripo3d", name: "Tripo3D", url: "https://www.tripo3d.ai", cat: "3D и утилиты", desc: "Быстрая генерация 3D-мешей", badge: "Кредиты/мес", tags: "3d mesh" }
  ];

  const CATEGORIES = [
    "Все", "★ Избранное", "Чат и LLM", "Поиск и учёба",
    "Картинки", "Видео", "Музыка и голос", "Код и веб", "3D и утилиты"
  ];

  let activeCat = "Все";
  let editingId = null;

  const $ = (id) => document.getElementById(id);

  function loadJson(key, fallback) {
    try {
      const raw = localStorage.getItem(key);
      return raw ? JSON.parse(raw) : fallback;
    } catch (_) {
      return fallback;
    }
  }

  function saveJson(key, value) {
    try { localStorage.setItem(key, JSON.stringify(value)); } catch (_) {}
  }

  function getCustom() { return loadJson(STORAGE_CUSTOM, []); }
  function getFavs() { return new Set(loadJson(STORAGE_FAVS, [])); }
  function getRecent() { return loadJson(STORAGE_RECENT, []); }

  function getAllAIs() {
    return [...getCustom().map(x => ({ ...x, custom: true })), ...DEFAULT_AIS];
  }

  function escapeHtml(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function isValidHttpUrl(str) {
    try {
      const u = new URL(str);
      return u.protocol === "http:" || u.protocol === "https:";
    } catch (_) {
      return false;
    }
  }

  function recordRecent(ai) {
    const recent = getRecent().filter(r => r.url !== ai.url);
    recent.unshift({ id: ai.id, name: ai.name, url: ai.url });
    saveJson(STORAGE_RECENT, recent.slice(0, 8));
  }

  function openAI(ai, inChrome) {
    recordRecent(ai);
    renderRecent();
    if (window.AndroidBridge) {
      if (inChrome) {
        window.AndroidBridge.openInChromeTab(ai.url);
      } else {
        window.AndroidBridge.openInNewTab(ai.url, ai.name);
      }
    } else {
      window.open(ai.url, "_blank", "noopener");
    }
  }

  function toggleFav(id) {
    const favs = getFavs();
    if (favs.has(id)) favs.delete(id); else favs.add(id);
    saveJson(STORAGE_FAVS, Array.from(favs));
    render();
  }

  function renderChips() {
    $("categoryChips").innerHTML = CATEGORIES.map(cat =>
      `<button type="button" class="chip ${cat === activeCat ? "active" : ""}" data-cat="${escapeHtml(cat)}">${escapeHtml(cat)}</button>`
    ).join("");
  }

  function renderRecent() {
    const list = getRecent();
    if (!list.length) {
      $("recentSection").style.display = "none";
      return;
    }
    $("recentSection").style.display = "block";
    $("recentRow").innerHTML = list.map((r, i) =>
      `<button type="button" class="recent-pill" data-recent="${i}">${escapeHtml(r.name)}</button>`
    ).join("");
  }

  function render() {
    const q = $("searchInput").value.trim().toLowerCase();
    $("searchClear").style.display = q ? "block" : "none";

    const favs = getFavs();
    const all = getAllAIs();
    $("counter").textContent = `${all.length} сервисов · ${favs.size} в избранном`;

    const filtered = all.filter(ai => {
      if (activeCat === "★ Избранное" && !favs.has(ai.id)) return false;
      if (activeCat !== "Все" && activeCat !== "★ Избранное" && ai.cat !== activeCat) return false;
      if (!q) return true;
      const hay = `${ai.name} ${ai.cat} ${ai.desc || ""} ${ai.tags || ""} ${ai.url}`.toLowerCase();
      return hay.includes(q);
    });

    if (activeCat === "Все" && !q) {
      filtered.sort((a, b) => (favs.has(b.id) ? 1 : 0) - (favs.has(a.id) ? 1 : 0));
    }

    $("gridLabel").textContent = `${activeCat} (${filtered.length})`;
    $("emptyState").style.display = filtered.length ? "none" : "block";

    $("grid").innerHTML = filtered.map(ai => {
      const isFav = favs.has(ai.id);
      const badgeCls = ai.free ? "badge badge-free" : "badge";
      const badgeText = ai.badge || ai.cat;
      const editBtn = ai.custom
        ? `<button type="button" class="icon-btn" data-action="edit" data-id="${escapeHtml(ai.id)}" title="Редактировать">✎</button>`
        : "";
      return `
        <div class="card" data-id="${escapeHtml(ai.id)}">
          <div>
            <div class="card-top">
              <div class="card-title">${escapeHtml(ai.name)}</div>
              <button type="button" class="icon-btn ${isFav ? "fav" : ""}" data-action="fav" data-id="${escapeHtml(ai.id)}">${isFav ? "★" : "☆"}</button>
            </div>
            <div class="card-desc">${escapeHtml(ai.desc || ai.cat)}</div>
          </div>
          <div class="card-bottom">
            <span class="${badgeCls}">${escapeHtml(badgeText)}</span>
            <div class="icon-actions">
              ${editBtn}
              <button type="button" class="icon-btn" data-action="chrome" data-id="${escapeHtml(ai.id)}" title="Открыть в Chrome Tab">↗</button>
            </div>
          </div>
        </div>
      `;
    }).join("");
  }

  function openAddModal(existing) {
    editingId = existing ? existing.id : null;
    $("modalTitle").textContent = existing ? "Редактировать ИИ" : "Добавить нейросеть";
    $("fieldName").value = existing ? existing.name : "";
    $("fieldUrl").value = existing ? existing.url : "";
    $("fieldCat").value = existing ? existing.cat : "Чат и LLM";
    $("fieldDesc").value = existing ? (existing.desc || "") : "";
    $("btnDeleteCustom").style.display = existing ? "block" : "none";
    $("addModal").classList.add("open");
  }

  function closeAddModal() {
    editingId = null;
    $("addModal").classList.remove("open");
  }

  function saveCustomAI() {
    const name = $("fieldName").value.trim();
    let url = $("fieldUrl").value.trim();
    const cat = $("fieldCat").value;
    const desc = $("fieldDesc").value.trim();

    if (!name || !url) {
      alert("Укажите название и ссылку");
      return;
    }
    if (!/^https?:\/\//i.test(url)) url = "https://" + url;
    if (!isValidHttpUrl(url)) {
      alert("Некорректный URL (нужен http:// или https://)");
      return;
    }

    let custom = getCustom();
    if (editingId) {
      custom = custom.map(item =>
        item.id === editingId ? { ...item, name, url, cat, desc, badge: "Своя" } : item
      );
    } else {
      custom.unshift({
        id: "custom_" + Date.now(),
        name, url, cat, desc, badge: "Своя"
      });
    }
    saveJson(STORAGE_CUSTOM, custom);
    closeAddModal();
    render();
  }

  function deleteCustomAI() {
    if (!editingId) return;
    const custom = getCustom().filter(item => item.id !== editingId);
    saveJson(STORAGE_CUSTOM, custom);
    closeAddModal();
    render();
  }

  function openBackupModal() {
    const payload = {
      version: 1,
      custom: getCustom(),
      favs: Array.from(getFavs())
    };
    $("backupArea").value = JSON.stringify(payload, null, 2);
    $("backupModal").classList.add("open");
  }

  function importBackup() {
    try {
      const parsed = JSON.parse($("backupArea").value.trim());
      if (Array.isArray(parsed.custom)) {
        const clean = parsed.custom.filter(x => x && typeof x.name === "string" && isValidHttpUrl(x.url));
        saveJson(STORAGE_CUSTOM, clean);
      }
      if (Array.isArray(parsed.favs)) {
        saveJson(STORAGE_FAVS, parsed.favs.filter(x => typeof x === "string"));
      }
      $("backupModal").classList.remove("open");
      render();
      alert("Импорт выполнен");
    } catch (_) {
      alert("Ошибка: некорректный JSON");
    }
  }

  $("categoryChips").addEventListener("click", (e) => {
    const btn = e.target.closest(".chip");
    if (!btn) return;
    activeCat = btn.dataset.cat;
    renderChips();
    render();
  });

  $("recentRow").addEventListener("click", (e) => {
    const btn = e.target.closest(".recent-pill");
    if (!btn) return;
    const item = getRecent()[Number(btn.dataset.recent)];
    if (item) openAI(item, false);
  });

  $("grid").addEventListener("click", (e) => {
    const actionBtn = e.target.closest("[data-action]");
    const card = e.target.closest(".card");
    if (!card) return;
    const id = card.dataset.id;
    const ai = getAllAIs().find(x => x.id === id);
    if (!ai) return;

    if (actionBtn) {
      e.stopPropagation();
      const act = actionBtn.dataset.action;
      if (act === "fav") toggleFav(ai.id);
      else if (act === "chrome") openAI(ai, true);
      else if (act === "edit") openAddModal(ai);
      return;
    }
    openAI(ai, false);
  });

  $("searchInput").addEventListener("input", render);
  $("searchClear").addEventListener("click", () => {
    $("searchInput").value = "";
    render();
  });

  $("btnAdd").addEventListener("click", () => openAddModal(null));
  $("btnCancelAdd").addEventListener("click", closeAddModal);
  $("btnSaveAdd").addEventListener("click", saveCustomAI);
  $("btnDeleteCustom").addEventListener("click", deleteCustomAI);

  $("btnBackup").addEventListener("click", openBackupModal);
  $("btnCloseBackup").addEventListener("click", () => $("backupModal").classList.remove("open"));
  $("btnImportBackup").addEventListener("click", importBackup);
  $("btnCopyBackup").addEventListener("click", () => {
    const txt = $("backupArea").value;
    if (window.AndroidBridge) {
      window.AndroidBridge.copyText(txt);
    } else if (navigator.clipboard) {
      navigator.clipboard.writeText(txt);
    }
  });

  renderChips();
  renderRecent();
  render();
})();
