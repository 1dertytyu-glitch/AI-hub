(function () {
  "use strict";

  const STORAGE_STATE = "aihub_state_v2";
  const LEGACY_CUSTOM = "aihub_custom_v1";
  const LEGACY_FAVS = "aihub_favs_v1";
  const LEGACY_RECENT = "aihub_recent_v1";

  // pricing: "free" | "freemium" | "paid"
  // auth: "none" | "optional" | "required" | "oauth"
  // lang: "ru" | "multi" | "en"
  // device: "mobile" | "desktop"
  const DEFAULT_AIS = [
    // === Чат и LLM (22) ===
    { id: "duckai", name: "Duck.ai", url: "https://duck.ai", cat: "Чат и LLM", pricing: "free", auth: "none", lang: "multi", device: "mobile", oss: false, freeNote: "Без рег.", desc: "Анонимный чат с разными LLM без аккаунта", tags: "приватность анонимно gpt claude llama" },
    { id: "lmarena", name: "LMArena", url: "https://lmarena.ai", cat: "Чат и LLM", pricing: "free", auth: "none", lang: "multi", device: "mobile", oss: false, freeNote: "Без рег.", desc: "Сравнение топовых моделей вслепую и напрямую", tags: "бенчмарк сравнение тест" },
    { id: "deepseek", name: "DeepSeek", url: "https://chat.deepseek.com", cat: "Чат и LLM", pricing: "free", auth: "required", lang: "multi", device: "mobile", oss: true, freeNote: "Бесплатно", desc: "Мощные открытые модели R1 и V3 с рассуждением", tags: "китай код логика r1 v3" },
    { id: "qwen", name: "Qwen Chat", url: "https://chat.qwen.ai", cat: "Чат и LLM", pricing: "free", auth: "optional", lang: "multi", device: "mobile", oss: true, freeNote: "Бесплатно", desc: "Мультимодальный чат Alibaba: текст, код, фото, видео", tags: "alibaba открытая мультимодальный" },
    { id: "huggingchat", name: "HuggingChat", url: "https://huggingface.co/chat", cat: "Чат и LLM", pricing: "free", auth: "optional", lang: "multi", device: "mobile", oss: true, freeNote: "Open Source", desc: "Открытые модели (Llama, Qwen, Mistral и др.)", tags: "opensource llama hf" },
    { id: "aistudio", name: "Google AI Studio", url: "https://aistudio.google.com", cat: "Чат и LLM", pricing: "free", auth: "oauth", lang: "multi", device: "desktop", oss: false, freeNote: "Free API", desc: "Песочница Gemini с большим контекстом и API-ключами", tags: "google api контекст разработчики" },
    { id: "groq", name: "GroqChat", url: "https://chat.groq.com", cat: "Чат и LLM", pricing: "free", auth: "required", lang: "multi", device: "mobile", oss: true, freeNote: "Мгновенный", desc: "Сверхбыстрый инференс открытых моделей на LPU", tags: "быстрый api llama qwen" },
    { id: "gigachat", name: "GigaChat", url: "https://giga.chat", cat: "Чат и LLM", pricing: "free", auth: "required", lang: "ru", device: "mobile", oss: false, freeNote: "RU", desc: "Русскоязычный ассистент от Сбера с генерацией картинок", tags: "русский сбер текст" },
    { id: "alice", name: "Алиса AI", url: "https://alice.yandex.ru", cat: "Чат и LLM", pricing: "free", auth: "optional", lang: "ru", device: "mobile", oss: false, freeNote: "RU", desc: "Чат на базе YandexGPT с поиском", tags: "русский яндекс" },
    { id: "chatgpt", name: "ChatGPT", url: "https://chatgpt.com", cat: "Чат и LLM", pricing: "freemium", auth: "optional", lang: "multi", device: "mobile", oss: false, freeNote: "Лимит/день", desc: "Универсальный чат OpenAI (поиск, файлы, голос, картинки)", tags: "openai gpt plus pro" },
    { id: "gemini", name: "Gemini", url: "https://gemini.google.com", cat: "Чат и LLM", pricing: "freemium", auth: "oauth", lang: "multi", device: "mobile", oss: false, freeNote: "OAuth→↗", desc: "ИИ-ассистент Google (лучше открывать через ↗)", tags: "google pro подписка фото" },
    { id: "claude", name: "Claude", url: "https://claude.ai", cat: "Чат и LLM", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Лимит/день", desc: "Сильный код, артефакты и работа с большими текстами", tags: "anthropic код текст pro" },
    { id: "grok", name: "Grok", url: "https://grok.com", cat: "Чат и LLM", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Лимит/день", desc: "Чат xAI с веб-поиском и генерацией изображений", tags: "xai поиск картинки" },
    { id: "copilot", name: "Microsoft Copilot", url: "https://copilot.microsoft.com", cat: "Чат и LLM", pricing: "freemium", auth: "optional", lang: "multi", device: "mobile", oss: false, freeNote: "Беспл. старт", desc: "Ассистент Microsoft с поиском и голосом", tags: "microsoft bing поиск" },
    { id: "lechat", name: "Mistral Le Chat", url: "https://chat.mistral.ai", cat: "Чат и LLM", pricing: "freemium", auth: "optional", lang: "multi", device: "mobile", oss: true, freeNote: "Быстрый", desc: "Быстрые европейские модели, поиск и canvas", tags: "mistral европа скорость" },
    { id: "kimi", name: "Kimi", url: "https://kimi.moonshot.cn", cat: "Чат и LLM", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Большой конт.", desc: "Хорошо переваривает длинные документы и PDF", tags: "pdf документы китай" },
    { id: "poe", name: "Poe", url: "https://poe.com", cat: "Чат и LLM", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Очки/день", desc: "Агрегатор разных чат-моделей и пользовательских ботов", tags: "агрегатор боты" },
    { id: "openrouter", name: "OpenRouter Chat", url: "https://openrouter.ai/chat", cat: "Чат и LLM", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Free теги", desc: "Сотни моделей в одном окне (есть фильтр :free)", tags: "агрегатор api fallback" },
    { id: "characterai", name: "Character.ai", url: "https://character.ai", cat: "Чат и LLM", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "С рекламой/лим.", desc: "Ролевые ИИ-персонажи и кастомные диалоги", tags: "персонажи ролевки" },
    { id: "pi", name: "Pi.ai", url: "https://pi.ai", cat: "Чат и LLM", pricing: "free", auth: "optional", lang: "en", device: "mobile", oss: false, freeNote: "Разговорный", desc: "Мягкий разговорный ИИ-собеседник с голосом", tags: "диалог голос поддержка" },
    { id: "metaai", name: "Meta AI", url: "https://www.meta.ai", cat: "Чат и LLM", pricing: "free", auth: "optional", lang: "en", device: "mobile", oss: true, freeNote: "Llama", desc: "Чат и быстрая генерация картинок на базе Llama", tags: "meta llama картинки" },
    { id: "jasper", name: "Jasper AI", url: "https://www.jasper.ai", cat: "Чат и LLM", pricing: "paid", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Триал/Платн.", desc: "Маркетинговый ИИ-копирайтинг для брендов и команд", tags: "маркетинг копирайтинг подписка" },

    // === Поиск и учёба (13) ===
    { id: "semanticscholar", name: "Semantic Scholar", url: "https://www.semanticscholar.org", cat: "Поиск и учёба", pricing: "free", auth: "none", lang: "en", device: "mobile", oss: false, freeNote: "Без рег.", desc: "Научный поисковик со сводками статей", tags: "наука статьи рефераты" },
    { id: "notebooklm", name: "NotebookLM", url: "https://notebooklm.google.com", cat: "Поиск и учёба", pricing: "freemium", auth: "oauth", lang: "multi", device: "mobile", oss: false, freeNote: "OAuth→↗", desc: "Разбор PDF, сайтов, видео и генерация аудиообзоров", tags: "учёба pdf подкаст конспект" },
    { id: "perplexity", name: "Perplexity", url: "https://www.perplexity.ai", cat: "Поиск и учёба", pricing: "freemium", auth: "optional", lang: "multi", device: "mobile", oss: false, freeNote: "Без рег.", desc: "ИИ-поисковик со ссылками на реальные источники", tags: "поиск источники ресерч" },
    { id: "youcom", name: "You.com", url: "https://you.com", cat: "Поиск и учёба", pricing: "freemium", auth: "optional", lang: "multi", device: "mobile", oss: false, freeNote: "Лимит/день", desc: "ИИ-поиск и переключение между моделями", tags: "поиск мультимодель" },
    { id: "consensus", name: "Consensus", url: "https://consensus.app", cat: "Поиск и учёба", pricing: "freemium", auth: "optional", lang: "en", device: "mobile", oss: false, freeNote: "Наука", desc: "Поиск ответов напрямую по рецензируемым статьям", tags: "наука исследования диплом" },
    { id: "elicit", name: "Elicit", url: "https://elicit.com", cat: "Поиск и учёба", pricing: "freemium", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Кредиты", desc: "Автоматические таблицы и обзоры научных работ", tags: "наука таблицы ресерч" },
    { id: "scispace", name: "SciSpace", url: "https://typeset.io", cat: "Поиск и учёба", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Лимит/день", desc: "Чтение и объяснение сложных научных PDF", tags: "pdf наука учёба" },
    { id: "exa", name: "Exa Search", url: "https://exa.ai", cat: "Поиск и учёба", pricing: "freemium", auth: "optional", lang: "en", device: "mobile", oss: false, freeNote: "Веб-поиск", desc: "Нейросетевой поиск по смыслу страниц", tags: "поиск api веб" },
    { id: "gamma", name: "Gamma", url: "https://gamma.app", cat: "Поиск и учёба", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Кредиты", desc: "Готовые презентации и лендинги по тексту", tags: "презентации слайды учёба" },
    { id: "napkin", name: "Napkin AI", url: "https://www.napkin.ai", cat: "Поиск и учёба", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Кредиты/нед", desc: "Превращает текст в схемы, диаграммы и инфографику", tags: "схемы диаграммы инфографика" },
    { id: "deepl", name: "DeepL", url: "https://www.deepl.com/translator", cat: "Поиск и учёба", pricing: "freemium", auth: "none", lang: "multi", device: "mobile", oss: false, freeNote: "Без рег.", desc: "Точный нейросетевой переводчик текстов и файлов", tags: "перевод языки документы" },
    { id: "quillbot", name: "QuillBot", url: "https://quillbot.com", cat: "Поиск и учёба", pricing: "freemium", auth: "optional", lang: "multi", device: "mobile", oss: false, freeNote: "Без рег.", desc: "Перефразирование, грамматика и суммаризация", tags: "перефразирование текст грамматика" },
    { id: "notionai", name: "Notion AI", url: "https://www.notion.so/product/ai", cat: "Поиск и учёба", pricing: "paid", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Подписка", desc: "Встроенный ИИ для заметок, баз знаний и документов", tags: "заметки продуктивность подписка" },

    // === Картинки (16) ===
    { id: "pollinations", name: "Pollinations", url: "https://pollinations.ai", cat: "Картинки", pricing: "free", auth: "none", lang: "en", device: "mobile", oss: true, freeNote: "Без рег.", desc: "Бесплатная генерация картинок и текста без аккаунта", tags: "без регистрации бесплатно арт" },
    { id: "hf_flux", name: "FLUX.1 Schnell (HF)", url: "https://huggingface.co/spaces/black-forest-labs/FLUX.1-schnell", cat: "Картинки", pricing: "free", auth: "none", lang: "en", device: "mobile", oss: true, freeNote: "Без рег.", desc: "Быстрая открытая модель FLUX.1 на Hugging Face", tags: "flux huggingface open source" },
    { id: "leonardo", name: "Leonardo AI", url: "https://app.leonardo.ai", cat: "Картинки", pricing: "freemium", auth: "required", lang: "en", device: "mobile", oss: false, freeNote: "Кредиты/день", desc: "Фотореализм, арт и стили с ежедневным пополнением", tags: "арт фото дизайн" },
    { id: "ideogram", name: "Ideogram", url: "https://ideogram.ai", cat: "Картинки", pricing: "freemium", auth: "required", lang: "en", device: "mobile", oss: false, freeNote: "Лимит/нед", desc: "Лучшая работа с читаемым текстом, постерами и лого", tags: "текст постер логотип" },
    { id: "recraft", name: "Recraft", url: "https://www.recraft.ai", cat: "Картинки", pricing: "freemium", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Кредиты/день", desc: "Векторные иллюстрации (SVG), иконки и бренд-ассеты", tags: "svg вектор дизайн иконки" },
    { id: "bingimg", name: "Microsoft Designer", url: "https://designer.microsoft.com/image-creator", cat: "Картинки", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Бусты/день", desc: "Генератор картинок и шаблонов от Microsoft", tags: "microsoft дизайн постер" },
    { id: "krea", name: "Krea AI", url: "https://www.krea.ai", cat: "Картинки", pricing: "freemium", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Лимит/день", desc: "Генерация в реальном времени и сильный апскейл", tags: "апскейл реалтайм" },
    { id: "seaart", name: "SeaArt", url: "https://www.seaart.ai", cat: "Картинки", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: true, freeNote: "Стамина/день", desc: "Огромный каталог моделей, чекпоинтов и LoRA", tags: "anime sd lora flux" },
    { id: "tensorart", name: "Tensor.Art", url: "https://tensor.art", cat: "Картинки", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: true, freeNote: "Кредиты/день", desc: "Облачный Stable Diffusion и Flux с LoRA", tags: "flux sd lora cloud" },
    { id: "civitai", name: "Civitai", url: "https://civitai.com", cat: "Картинки", pricing: "freemium", auth: "optional", lang: "en", device: "desktop", oss: true, freeNote: "Сообщество", desc: "Главная база открытых моделей, LoRA и онлайн-генератор", tags: "lora модели sd flux" },
    { id: "lexica", name: "Lexica", url: "https://lexica.art", cat: "Картинки", pricing: "freemium", auth: "optional", lang: "en", device: "mobile", oss: false, freeNote: "Галерея", desc: "Поиск готовых картинок и промптов + генерация", tags: "промпты галерея" },
    { id: "removebg", name: "Remove.bg", url: "https://www.remove.bg", cat: "Картинки", pricing: "freemium", auth: "none", lang: "multi", device: "mobile", oss: false, freeNote: "Без рег.", desc: "Моментальное удаление фона (HD платно)", tags: "фон вырезать фото" },
    { id: "upscale", name: "Upscale.media", url: "https://www.upscale.media", cat: "Картинки", pricing: "freemium", auth: "none", lang: "multi", device: "mobile", oss: false, freeNote: "Без рег.", desc: "Повышение разрешения и резкости изображений", tags: "апскейл качество фото" },
    { id: "firefly", name: "Adobe Firefly", url: "https://firefly.adobe.com", cat: "Картинки", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Кредиты/мес", desc: "Лицензионно чистая генерация и заливка Adobe", tags: "adobe дизайн фото" },
    { id: "midjourney", name: "Midjourney", url: "https://www.midjourney.com", cat: "Картинки", pricing: "paid", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Подписка", desc: "Эталонная художественная генерация и стиль", tags: "подписка арт фото топ" },
    { id: "magnific", name: "Magnific AI", url: "https://magnific.ai", cat: "Картинки", pricing: "paid", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Подписка", desc: "Креативный супер-апскейл и перерисовка деталей", tags: "апскейл детализация подписка" },

    // === Видео (11) ===
    { id: "kling", name: "Kling AI", url: "https://klingai.com", cat: "Видео", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Кредиты/мес", desc: "Реалистичное видео из текста и фото, управление камерой", tags: "видео анимация кино" },
    { id: "hailuo", name: "Hailuo AI", url: "https://hailuoai.video", cat: "Видео", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Кредиты", desc: "Плавные и динамичные ролики от MiniMax", tags: "minimax видео анимация" },
    { id: "luma", name: "Luma Dream Machine", url: "https://lumalabs.ai/dream-machine", cat: "Видео", pricing: "freemium", auth: "required", lang: "en", device: "mobile", oss: false, freeNote: "Лимит/мес", desc: "Кинематографичные ролики и ключевые кадры", tags: "видео кино кадры" },
    { id: "pika", name: "Pika", url: "https://pika.art", cat: "Видео", pricing: "freemium", auth: "required", lang: "en", device: "mobile", oss: false, freeNote: "Кредиты", desc: "Короткие ролики и креативные ИИ-эффекты", tags: "видео эффекты мемы" },
    { id: "pixverse", name: "PixVerse", url: "https://app.pixverse.ai", cat: "Видео", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Кредиты/день", desc: "Быстрая анимация картинок и шаблоны", tags: "видео анимация шаблоны" },
    { id: "vidu", name: "Vidu", url: "https://www.vidu.com", cat: "Видео", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Кредиты", desc: "Генерация видео с сохранением одного персонажа", tags: "видео персонажи аниме" },
    { id: "hedra", name: "Hedra", url: "https://www.hedra.com", cat: "Видео", pricing: "freemium", auth: "required", lang: "en", device: "mobile", oss: false, freeNote: "Лимит/день", desc: "Говорящие аватары и липсинк по аудио", tags: "липсинк аватар голос" },
    { id: "runway", name: "Runway", url: "https://app.runwayml.com", cat: "Видео", pricing: "paid", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Триал/Платн.", desc: "Профессиональная ИИ-видеостудия и Gen-модели", tags: "видео студия подписка" },
    { id: "sora", name: "Sora", url: "https://sora.com", cat: "Видео", pricing: "paid", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "ChatGPT Plus", desc: "Видео-генератор OpenAI (нужна подписка)", tags: "openai видео подписка" },
    { id: "heygen", name: "HeyGen", url: "https://www.heygen.com", cat: "Видео", pricing: "paid", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Триал/Платн.", desc: "Реалистичные аватары и видео-перевод с липсинком", tags: "аватар перевод видео подписка" },
    { id: "synthesia", name: "Synthesia", url: "https://www.synthesia.io", cat: "Видео", pricing: "paid", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Подписка", desc: "Студийные обучающие ролики с дикторами", tags: "презентация видео подписка" },

    // === Музыка и голос (9) ===
    { id: "vocalremover", name: "Vocal Remover", url: "https://vocalremover.org", cat: "Музыка и голос", pricing: "free", auth: "none", lang: "ru", device: "mobile", oss: false, freeNote: "Без рег.", desc: "Отделение вокала, минуса, смена темпа и тональности", tags: "минус вокал стемы аудио" },
    { id: "adobepodcast", name: "Adobe Enhance", url: "https://podcast.adobe.com/enhance", cat: "Музыка и голос", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Шумодав", desc: "Студийная очистка речи от эха и шумов", tags: "шумодав аудио подкаст" },
    { id: "suno", name: "Suno", url: "https://suno.com", cat: "Музыка и голос", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Кредиты/день", desc: "Полноценные песни с вокалом и текстом на русском", tags: "музыка песни вокал" },
    { id: "udio", name: "Udio", url: "https://www.udio.com", cat: "Музыка и голос", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Кредиты/день", desc: "Генерация треков с высоким качеством сведения", tags: "музыка треки аудио" },
    { id: "elevenlabs", name: "ElevenLabs", url: "https://elevenlabs.io", cat: "Музыка и голос", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "10k зн/мес", desc: "Реалистичный синтез речи, дубляж и клон голоса", tags: "озвучка tts голос" },
    { id: "fishaudio", name: "Fish Audio", url: "https://fish.audio", cat: "Музыка и голос", pricing: "freemium", auth: "optional", lang: "multi", device: "mobile", oss: true, freeNote: "Free лимит", desc: "Клонирование голоса и TTS на базе открытых моделей", tags: "tts клон голос opensource" },
    { id: "mubert", name: "Mubert", url: "https://mubert.com", cat: "Музыка и голос", pricing: "freemium", auth: "required", lang: "en", device: "mobile", oss: false, freeNote: "Лимит/мес", desc: "Фоновая музыка без авторских прав для роликов", tags: "фон бит музыка" },
    { id: "aiva", name: "AIVA", url: "https://www.aiva.ai", cat: "Музыка и голос", pricing: "freemium", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "3 скач/мес", desc: "Инструментальные и оркестровые саундтреки", tags: "саундтрек midi музыка" },
    { id: "descript", name: "Descript", url: "https://www.descript.com", cat: "Музыка и голос", pricing: "paid", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Триал/Платн.", desc: "Монтаж видео и подкастов как текстового документа", tags: "монтаж подкаст подписка" },

    // === Код и веб (9) ===
    { id: "blackbox", name: "Blackbox AI", url: "https://www.blackbox.ai", cat: "Код и веб", pricing: "freemium", auth: "optional", lang: "multi", device: "mobile", oss: false, freeNote: "Без рег.", desc: "Чат, отладка и генерация кода для разработчиков", tags: "код программирование" },
    { id: "phind", name: "Phind", url: "https://www.phind.com", cat: "Код и веб", pricing: "freemium", auth: "optional", lang: "en", device: "mobile", oss: false, freeNote: "Поиск кода", desc: "Быстрый технический поиск ответов по программированию", tags: "поиск программирование ошибки" },
    { id: "v0", name: "v0.dev", url: "https://v0.dev", cat: "Код и веб", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Кредиты/мес", desc: "Генерация UI-компонентов и веб-страниц от Vercel", tags: "react tailwind фронт ui" },
    { id: "bolt", name: "Bolt.new", url: "https://bolt.new", cat: "Код и веб", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: true, freeNote: "Токены/день", desc: "Сборка и запуск фуллстек веб-приложений в браузере", tags: "сайты фуллстек веб" },
    { id: "lovable", name: "Lovable", url: "https://lovable.dev", cat: "Код и веб", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Лимит/день", desc: "Создание готовых веб-приложений по описанию", tags: "сайты mvp стартап" },
    { id: "replit", name: "Replit", url: "https://replit.com", cat: "Код и веб", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Free тариф", desc: "Облачная IDE с ИИ-агентом и хостингом", tags: "ide хостинг агент" },
    { id: "ghcopilot", name: "GitHub Copilot", url: "https://github.com/features/copilot", cat: "Код и веб", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Free план", desc: "ИИ-ассистент в VS Code / GitHub с бесплатным лимитом", tags: "vscode github код" },
    { id: "cursor", name: "Cursor", url: "https://www.cursor.com", cat: "Код и веб", pricing: "paid", auth: "required", lang: "multi", device: "desktop", oss: false, freeNote: "Триал/Платн.", desc: "ИИ-редактор кода (форк VS Code) для больших проектов", tags: "ide редактор подписка" },
    { id: "framer", name: "Framer AI", url: "https://www.framer.com", cat: "Код и веб", pricing: "paid", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Free/Платн.", desc: "Конструктор сайтов с ИИ-дизайном и публикацией", tags: "сайты дизайн лендинг" },

    // === 3D и дизайн (5) ===
    { id: "canva", name: "Canva Magic", url: "https://www.canva.com", cat: "3D и дизайн", pricing: "freemium", auth: "required", lang: "multi", device: "mobile", oss: false, freeNote: "Free/Pro", desc: "Дизайн, соцсети, удаление фона и шаблоны с ИИ", tags: "дизайн постеры соцсети" },
    { id: "photoroom", name: "Photoroom", url: "https://www.photoroom.com", cat: "3D и дизайн", pricing: "freemium", auth: "optional", lang: "multi", device: "mobile", oss: false, freeNote: "Карточки", desc: "Студийные фоны и обработка фото товаров", tags: "маркетплейсы товар фон" },
    { id: "meshy", name: "Meshy", url: "https://www.meshy.ai", cat: "3D и дизайн", pricing: "freemium", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Кредиты/мес", desc: "3D-модели и текстуры по тексту или картинке", tags: "3d текстуры игры blender" },
    { id: "tripo3d", name: "Tripo3D", url: "https://www.tripo3d.ai", cat: "3D и дизайн", pricing: "freemium", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Кредиты/мес", desc: "Быстрое создание 3D-мешей из одного фото", tags: "3d mesh модели" },
    { id: "spline", name: "Spline AI", url: "https://spline.design", cat: "3D и дизайн", pricing: "freemium", auth: "required", lang: "en", device: "desktop", oss: false, freeNote: "Free/Платн.", desc: "Интерактивный 3D-редактор прямо в браузере", tags: "3d веб интерактив" },

    // === Агенты и API (4) ===
    { id: "hf_spaces", name: "Hugging Face Spaces", url: "https://huggingface.co/spaces", cat: "Агенты и API", pricing: "free", auth: "none", lang: "en", device: "mobile", oss: true, freeNote: "Без рег.", desc: "Тысячи бесплатных демо-нейросетей от сообщества", tags: "демо open source huggingface" },
    { id: "colab", name: "Google Colab", url: "https://colab.research.google.com", cat: "Агенты и API", pricing: "freemium", auth: "oauth", lang: "multi", device: "desktop", oss: false, freeNote: "OAuth→↗", desc: "Бесплатные облачные GPU для запуска Python и моделей", tags: "python gpu ноутбук" },
    { id: "dify", name: "Dify", url: "https://dify.ai", cat: "Агенты и API", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: true, freeNote: "Open Source", desc: "Конструктор ИИ-агентов, RAG и рабочих процессов", tags: "агенты rag автоматизация" },
    { id: "n8n", name: "n8n", url: "https://n8n.io", cat: "Агенты и API", pricing: "freemium", auth: "required", lang: "multi", device: "desktop", oss: true, freeNote: "Self-host", desc: "Визуальная автоматизация и ИИ-цепочки (есть OSS)", tags: "автоматизация боты api" }
  ];

  const CATEGORIES = [
    "Все", "★ Избранное", "Чат и LLM", "Поиск и учёба",
    "Картинки", "Видео", "Музыка и голос", "Код и веб",
    "3D и дизайн", "Агенты и API"
  ];

  const AVATAR_COLORS = [
    "#2563eb", "#0891b2", "#059669", "#7c3aed",
    "#db2777", "#ea580c", "#4f46e5", "#0d9488"
  ];

  const SORT_LABELS = {
    default: "Избранное ↑",
    freeFirst: "Сначала бесплатные",
    noRegFirst: "Сначала без рег.",
    popular: "Частые запуски",
    az: "A–Z"
  };

  let state = {
    custom: [],
    favs: [],
    recent: [],
    notes: {},
    stats: {},
    theme: "navy"
  };

  let ui = {
    cat: "Все",
    pricing: "all",     // all | free | freemium | paid
    auth: "all",        // all | noreg | reg | oauth
    onlyOss: false,
    onlyRu: false,
    onlyMobile: false,
    onlyNotes: false,
    onlyCustom: false,
    sort: "default",
    listMode: false
  };

  let editingId = null;
  let detailId = null;
  let pressTimer = null;

  const $ = (id) => document.getElementById(id);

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

  function avatarColor(id) {
    let h = 0;
    const s = String(id || "ai");
    for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) >>> 0;
    return AVATAR_COLORS[h % AVATAR_COLORS.length];
  }

  function monogram(name) {
    const clean = String(name || "AI").replace(/[^a-zA-Zа-яА-Я0-9\s]/g, "").trim();
    const parts = clean.split(/\s+/).filter(Boolean);
    if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
    return clean.slice(0, 2).toUpperCase() || "AI";
  }

  function showToast(msg) {
    const el = $("toast");
    el.textContent = msg;
    el.style.display = "block";
    clearTimeout(el._t);
    el._t = setTimeout(() => { el.style.display = "none"; }, 2200);
  }

  // --- Storage & Native Sync ---
  function loadLocalFallback() {
    try {
      const v2 = localStorage.getItem(STORAGE_STATE);
      if (v2) {
        const parsed = JSON.parse(v2);
        applyStateObject(parsed, false);
        return;
      }
      // One-time migration from v1 localStorage keys
      const c = JSON.parse(localStorage.getItem(LEGACY_CUSTOM) || "[]");
      const f = JSON.parse(localStorage.getItem(LEGACY_FAVS) || "[]");
      const r = JSON.parse(localStorage.getItem(LEGACY_RECENT) || "[]");
      state.custom = Array.isArray(c) ? c.map(normalizeCustom) : [];
      state.favs = Array.isArray(f) ? f : [];
      state.recent = Array.isArray(r) ? r : [];
    } catch (_) {}
  }

  function normalizeCustom(item) {
    return {
      id: item.id || ("custom_" + Date.now() + "_" + Math.floor(Math.random() * 1000)),
      name: String(item.name || "Без названия").slice(0, 48),
      url: String(item.url || ""),
      cat: item.cat || "Чат и LLM",
      pricing: ["free", "freemium", "paid"].includes(item.pricing) ? item.pricing : "freemium",
      auth: ["none", "optional", "required", "oauth"].includes(item.auth) ? item.auth : "required",
      lang: ["ru", "multi", "en"].includes(item.lang) ? item.lang : "multi",
      device: item.device === "desktop" ? "desktop" : "mobile",
      oss: Boolean(item.oss),
      freeNote: item.freeNote || "Своя",
      desc: String(item.desc || item.cat || "").slice(0, 90),
      tags: String(item.tags || "своя"),
      custom: true
    };
  }

  function applyStateObject(obj, persistLocal) {
    if (!obj || typeof obj !== "object") return;
    if (Array.isArray(obj.custom)) {
      state.custom = obj.custom.filter(x => x && isValidHttpUrl(x.url)).map(normalizeCustom);
    }
    if (Array.isArray(obj.favs)) {
      state.favs = obj.favs.filter(x => typeof x === "string");
    }
    if (Array.isArray(obj.recent)) {
      state.recent = obj.recent.filter(x => x && isValidHttpUrl(x.url)).slice(0, 10);
    }
    if (obj.notes && typeof obj.notes === "object") {
      state.notes = obj.notes;
    }
    if (obj.stats && typeof obj.stats === "object") {
      state.stats = obj.stats;
    }
    if (obj.theme && ["navy", "oled", "light"].includes(obj.theme)) {
      state.theme = obj.theme;
      document.documentElement.setAttribute("data-theme", state.theme);
    }
    if (persistLocal) {
      try { localStorage.setItem(STORAGE_STATE, JSON.stringify(state)); } catch (_) {}
    }
  }

  function persistState() {
    const json = JSON.stringify({
      version: 2,
      custom: state.custom,
      favs: state.favs,
      recent: state.recent,
      notes: state.notes,
      stats: state.stats
    });
    try { localStorage.setItem(STORAGE_STATE, json); } catch (_) {}
    if (window.AndroidBridge && window.AndroidBridge.saveCatalogState) {
      window.AndroidBridge.saveCatalogState(json);
    }
  }

  // Called by MainActivity when page finishes or native Add-to-Catalog / Theme changes
  window.aiHubSyncFromNative = function (jsonStr, hasNativeState) {
    try {
      const obj = JSON.parse(jsonStr);
      if (obj.theme && ["navy", "oled", "light"].includes(obj.theme)) {
        state.theme = obj.theme;
        document.documentElement.setAttribute("data-theme", state.theme);
      }
      if (hasNativeState) {
        applyStateObject(obj, true);
        renderAll();
      } else if (state.custom.length || state.favs.length || state.recent.length) {
        // Push migrated v1 localStorage up to native CatalogStore
        persistState();
      }
    } catch (_) {}
  };

  // Called by Android Back Button
  window.aiHubCloseTopModal = function () {
    const modals = ["detailModal", "filterModal", "addModal", "backupModal"];
    for (let i = 0; i < modals.length; i++) {
      const m = $(modals[i]);
      if (m.classList.contains("open")) {
        m.classList.remove("open");
        return true;
      }
    }
    return false;
  };

  function getAllAIs() {
    return [...state.custom.map(x => ({ ...x, custom: true })), ...DEFAULT_AIS];
  }

  function getFavSet() {
    return new Set(state.favs);
  }

  function isNoReg(ai) {
    return ai.auth === "none" || ai.auth === "optional";
  }

  function matchFilters(ai, ignoreCat) {
    const q = $("searchInput").value.trim().toLowerCase();
    const favs = getFavSet();

    if (!ignoreCat) {
      if (ui.cat === "★ Избранное" && !favs.has(ai.id)) return false;
      if (ui.cat !== "Все" && ui.cat !== "★ Избранное" && ai.cat !== ui.cat) return false;
    }
    if (ui.pricing !== "all" && ai.pricing !== ui.pricing) return false;
    if (ui.auth === "noreg" && !isNoReg(ai)) return false;
    if (ui.auth === "reg" && isNoReg(ai)) return false;
    if (ui.auth === "oauth" && ai.auth !== "oauth") return false;
    if (ui.onlyOss && !ai.oss) return false;
    if (ui.onlyRu && ai.lang !== "ru" && ai.lang !== "multi") return false;
    if (ui.onlyMobile && ai.device !== "mobile") return false;
    if (ui.onlyNotes && !(state.notes[ai.id] || "").trim()) return false;
    if (ui.onlyCustom && !ai.custom) return false;

    if (q) {
      const extraTokens = [
        ai.pricing === "free" ? "бесплатно free" : ai.pricing === "paid" ? "платно подписка paid" : "условно freemium лимит",
        isNoReg(ai) ? "без регистрации noreg" : "с регистрацией аккаунт",
        ai.auth === "oauth" ? "google oauth" : "",
        ai.oss ? "open source opensource открытая" : "",
        state.notes[ai.id] || ""
      ].join(" ");
      const hay = `${ai.name} ${ai.cat} ${ai.desc || ""} ${ai.tags || ""} ${ai.url} ${extraTokens}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  }

  function sortList(list) {
    const favs = getFavSet();
    const priceRank = { free: 0, freemium: 1, paid: 2 };
    const authRank = { none: 0, optional: 1, required: 2, oauth: 3 };
    const copy = list.slice();

    copy.sort((a, b) => {
      if (ui.sort === "freeFirst") {
        const d = (priceRank[a.pricing] || 1) - (priceRank[b.pricing] || 1);
        if (d !== 0) return d;
        return a.name.localeCompare(b.name, "ru");
      }
      if (ui.sort === "noRegFirst") {
        const d = (authRank[a.auth] || 2) - (authRank[b.auth] || 2);
        if (d !== 0) return d;
        return a.name.localeCompare(b.name, "ru");
      }
      if (ui.sort === "popular") {
        const ca = Number(state.stats[a.id] || 0);
        const cb = Number(state.stats[b.id] || 0);
        if (cb !== ca) return cb - ca;
        return (favs.has(b.id) ? 1 : 0) - (favs.has(a.id) ? 1 : 0);
      }
      if (ui.sort === "az") {
        return a.name.localeCompare(b.name, "ru");
      }
      // default: favorites first
      return (favs.has(b.id) ? 1 : 0) - (favs.has(a.id) ? 1 : 0);
    });
    return copy;
  }

  function countActiveFilters() {
    let n = 0;
    if (ui.pricing !== "all") n++;
    if (ui.auth !== "all") n++;
    if (ui.onlyOss) n++;
    if (ui.onlyRu) n++;
    if (ui.onlyMobile) n++;
    if (ui.onlyNotes) n++;
    if (ui.onlyCustom) n++;
    return n;
  }

  function resetAllFilters() {
    ui.pricing = "all";
    ui.auth = "all";
    ui.onlyOss = false;
    ui.onlyRu = false;
    ui.onlyMobile = false;
    ui.onlyNotes = false;
    ui.onlyCustom = false;
    ui.sort = "default";
    $("searchInput").value = "";
    renderAll();
  }

  function openAI(ai, mode) {
    // mode: "webview" | "desktop" | "chrome"
    state.recent = state.recent.filter(r => r.url !== ai.url);
    state.recent.unshift({ id: ai.id, name: ai.name, url: ai.url });
    state.recent = state.recent.slice(0, 10);
    state.stats[ai.id] = Number(state.stats[ai.id] || 0) + 1;
    persistState();
    renderRecent();

    if (window.AndroidBridge) {
      if (mode === "chrome") window.AndroidBridge.openInChromeTab(ai.url);
      else if (mode === "desktop") window.AndroidBridge.openInDesktopTab(ai.url, ai.name);
      else window.AndroidBridge.openInNewTab(ai.url, ai.name);
    } else {
      window.open(ai.url, "_blank", "noopener");
    }
  }

  function toggleFav(id) {
    const s = getFavSet();
    if (s.has(id)) s.delete(id); else s.add(id);
    state.favs = Array.from(s);
    persistState();
    renderAll();
  }

  function renderPricingBadge(ai) {
    if (ai.pricing === "free") return `<span class="badge b-free">Бесплатно</span>`;
    if (ai.pricing === "paid") return `<span class="badge b-paid">Платно/Триал</span>`;
    return `<span class="badge b-freemium">${escapeHtml(ai.freeNote || "Усл.-беспл.")}</span>`;
  }

  function renderAuthBadge(ai) {
    if (ai.auth === "none") return `<span class="badge b-noreg">Без рег.</span>`;
    if (ai.auth === "optional") return `<span class="badge b-noreg">Можно без рег.</span>`;
    if (ai.auth === "oauth") return `<span class="badge b-oauth">Google ↗</span>`;
    return `<span class="badge b-reg">Регистрация</span>`;
  }

  function renderCategories() {
    $("categoryChips").innerHTML = CATEGORIES.map(cat =>
      `<button type="button" class="chip ${cat === ui.cat ? "active" : ""}" data-cat="${escapeHtml(cat)}">${escapeHtml(cat)}</button>`
    ).join("");
  }

  function renderQuickFilters() {
    const defs = [
      { key: "p_free", label: "Бесплатные", active: ui.pricing === "free", cls: "active-free" },
      { key: "p_freemium", label: "Условно-беспл.", active: ui.pricing === "freemium", cls: "active-freemium" },
      { key: "p_paid", label: "Платные", active: ui.pricing === "paid", cls: "active-paid" },
      { key: "a_noreg", label: "Без рег.", active: ui.auth === "noreg", cls: "active-noreg" },
      { key: "a_reg", label: "С рег.", active: ui.auth === "reg", cls: "active-generic" },
      { key: "a_oauth", label: "Google ↗", active: ui.auth === "oauth", cls: "active-generic" },
      { key: "f_oss", label: "Open Source", active: ui.onlyOss, cls: "active-generic" },
      { key: "f_ru", label: "RU ок", active: ui.onlyRu, cls: "active-generic" },
      { key: "f_mob", label: "С телефона", active: ui.onlyMobile, cls: "active-generic" }
    ];
    $("quickFilterChips").innerHTML = defs.map(d =>
      `<button type="button" class="fchip ${d.active ? d.cls : ""}" data-qf="${d.key}">${d.label}</button>`
    ).join("");
  }

  function renderRecent() {
    if (!state.recent.length) {
      $("recentSection").style.display = "none";
      return;
    }
    $("recentSection").style.display = "block";
    $("recentRow").innerHTML = state.recent.map((r, i) =>
      `<button type="button" class="quick-pill" data-recent="${i}"><span class="quick-dot" style="background:${avatarColor(r.id)}"></span>${escapeHtml(r.name)}</button>`
    ).join("");
  }

  function renderAll() {
    renderCategories();
    renderQuickFilters();
    renderRecent();

    const q = $("searchInput").value.trim();
    $("searchClear").style.display = q ? "block" : "none";

    const all = getAllAIs();
    const favs = getFavSet();

    // Update top stats across entire catalog
    let cFree = 0, cFreemium = 0, cPaid = 0, cNoReg = 0;
    all.forEach(ai => {
      if (ai.pricing === "free") cFree++;
      else if (ai.pricing === "paid") cPaid++;
      else cFreemium++;
      if (isNoReg(ai)) cNoReg++;
    });
    $("statFree").textContent = cFree;
    $("statFreemium").textContent = cFreemium;
    $("statPaid").textContent = cPaid;
    $("statNoReg").textContent = cNoReg;

    $("counter").textContent = `${all.length} ИИ · ${favs.size} избр. · ${state.custom.length} своих`;

    const activeCount = countActiveFilters();
    $("btnFilterSheet").textContent = activeCount > 0 ? `Фильтры (${activeCount})` : "Фильтры";
    if (activeCount > 0 || q) {
      const parts = [];
      if (ui.pricing === "free") parts.push("Бесплатные");
      if (ui.pricing === "freemium") parts.push("Условно-беспл.");
      if (ui.pricing === "paid") parts.push("Платные/Триал");
      if (ui.auth === "noreg") parts.push("Без рег.");
      if (ui.auth === "reg") parts.push("С рег.");
      if (ui.auth === "oauth") parts.push("Google OAuth");
      if (ui.onlyOss) parts.push("OSS");
      if (ui.onlyRu) parts.push("RU");
      if (ui.onlyMobile) parts.push("Моб.");
      if (ui.onlyNotes) parts.push("С заметками");
      if (ui.onlyCustom) parts.push("Мои");
      if (q) parts.push(`«${q}»`);
      $("activeFilterBar").style.display = "flex";
      $("activeFilterText").textContent = "Активно: " + parts.join(" · ");
    } else {
      $("activeFilterBar").style.display = "none";
    }

    const filtered = sortList(all.filter(ai => matchFilters(ai, false)));
    $("gridLabel").textContent = `${ui.cat} (${filtered.length})`;
    $("sortLabel").textContent = SORT_LABELS[ui.sort] || "";
    $("emptyState").style.display = filtered.length ? "none" : "block";

    const grid = $("grid");
    grid.classList.toggle("list-mode", ui.listMode);
    $("btnViewToggle").textContent = ui.listMode ? "▦" : "☰";

    grid.innerHTML = filtered.map(ai => {
      const isFav = favs.has(ai.id);
      const hasNote = Boolean((state.notes[ai.id] || "").trim());
      const ossBadge = ai.oss ? `<span class="badge b-oss">OSS</span>` : "";
      const noteDot = hasNote ? " 📝" : "";
      return `
        <div class="card" data-id="${escapeHtml(ai.id)}">
          <div class="card-main">
            <div class="card-head">
              <div class="avatar" style="background:${avatarColor(ai.id)}">${escapeHtml(monogram(ai.name))}</div>
              <div class="title-col">
                <div class="card-title">${escapeHtml(ai.name)}${noteDot}</div>
                <div class="card-cat">${escapeHtml(ai.cat)}</div>
              </div>
            </div>
            <div class="card-desc">${escapeHtml(ai.desc || ai.cat)}</div>
            <div class="badges-row">
              ${renderPricingBadge(ai)}
              ${renderAuthBadge(ai)}
              ${ossBadge}
            </div>
          </div>
          <div class="card-bottom">
            <div class="icon-actions">
              <button type="button" class="icon-btn ${isFav ? "fav" : ""}" data-action="fav" data-id="${escapeHtml(ai.id)}" title="В избранное">${isFav ? "★" : "☆"}</button>
              <button type="button" class="icon-btn" data-action="detail" data-id="${escapeHtml(ai.id)}" title="Подробнее">⋯</button>
            </div>
            <button type="button" class="icon-btn" data-action="chrome" data-id="${escapeHtml(ai.id)}" title="Chrome Tab (OAuth)">↗</button>
          </div>
        </div>
      `;
    }).join("");
  }

  // --- Filter Bottom Sheet ---
  function syncFilterSheetUI() {
    $("fltPricing").querySelectorAll(".opt-btn").forEach(b => b.classList.toggle("selected", b.dataset.val === ui.pricing));
    $("fltAuth").querySelectorAll(".opt-btn").forEach(b => b.classList.toggle("selected", b.dataset.val === ui.auth));
    $("fltSort").querySelectorAll(".opt-btn").forEach(b => b.classList.toggle("selected", b.dataset.val === ui.sort));
    $("fltExtra").querySelectorAll(".opt-btn").forEach(b => b.classList.toggle("selected", Boolean(ui[b.dataset.flag])));
  }

  function openFilterSheet() {
    syncFilterSheetUI();
    $("filterModal").classList.add("open");
  }

  // --- Card Detail Sheet ---
  function openDetailSheet(ai) {
    detailId = ai.id;
    $("detailAvatar").textContent = monogram(ai.name);
    $("detailAvatar").style.background = avatarColor(ai.id);
    $("detailName").textContent = ai.name;
    $("detailUrl").textContent = ai.url;
    $("detailDesc").textContent = ai.desc || ai.cat;

    const isFav = getFavSet().has(ai.id);
    $("detailFavBtn").textContent = isFav ? "★" : "☆";
    $("detailFavBtn").classList.toggle("fav", isFav);

    const langTxt = ai.lang === "ru" ? "RU" : ai.lang === "multi" ? "RU/EN" : "EN";
    const devTxt = ai.device === "desktop" ? "Лучше ПК" : "С телефона";
    const launches = Number(state.stats[ai.id] || 0);
    $("detailBadges").innerHTML =
      renderPricingBadge(ai) +
      renderAuthBadge(ai) +
      (ai.oss ? `<span class="badge b-oss">Open Source</span>` : "") +
      `<span class="badge b-reg">${langTxt}</span>` +
      `<span class="badge b-reg">${devTxt}</span>`;

    $("detailMeta").textContent = `Категория: ${ai.cat} · Запусков: ${launches}`;
    $("detailNoteInput").value = state.notes[ai.id] || "";
    $("detailEditBtn").style.display = ai.custom ? "inline-flex" : "none";
    $("detailModal").classList.add("open");
  }

  function saveDetailNote() {
    if (!detailId) return;
    const val = $("detailNoteInput").value.trim();
    if (val) state.notes[detailId] = val;
    else delete state.notes[detailId];
    persistState();
  }

  // --- Add / Edit Custom AI ---
  function openAddModal(existing) {
    editingId = existing ? existing.id : null;
    $("modalTitle").textContent = existing ? "Редактировать ИИ" : "Добавить нейросеть";
    $("fieldName").value = existing ? existing.name : "";
    $("fieldUrl").value = existing ? existing.url : "";
    $("fieldCat").value = existing ? existing.cat : "Чат и LLM";
    $("fieldPricing").value = existing ? existing.pricing : "freemium";
    $("fieldAuth").value = existing ? existing.auth : "required";
    $("fieldLang").value = existing ? existing.lang : "multi";
    $("fieldOss").checked = existing ? Boolean(existing.oss) : false;
    $("fieldDesc").value = existing ? (existing.desc || "") : "";
    $("fieldTags").value = existing ? (existing.tags || "") : "";
    $("btnDeleteCustom").style.display = existing ? "inline-flex" : "none";
    $("addModal").classList.add("open");
  }

  function saveCustomAI() {
    const name = $("fieldName").value.trim();
    let url = $("fieldUrl").value.trim();
    if (!name || !url) {
      showToast("Укажите название и ссылку");
      return;
    }
    if (!/^https?:\/\//i.test(url)) url = "https://" + url;
    if (!isValidHttpUrl(url)) {
      showToast("Некорректный URL");
      return;
    }

    const entry = normalizeCustom({
      id: editingId || ("custom_" + Date.now()),
      name,
      url,
      cat: $("fieldCat").value,
      pricing: $("fieldPricing").value,
      auth: $("fieldAuth").value,
      lang: $("fieldLang").value,
      device: "mobile",
      oss: $("fieldOss").checked,
      freeNote: $("fieldPricing").value === "free" ? "Бесплатно" : $("fieldPricing").value === "paid" ? "Платно" : "Своя",
      desc: $("fieldDesc").value.trim() || $("fieldCat").value,
      tags: $("fieldTags").value.trim() || "своя"
    });

    if (editingId) {
      state.custom = state.custom.map(x => x.id === editingId ? entry : x);
    } else {
      state.custom.unshift(entry);
    }
    persistState();
    $("addModal").classList.remove("open");
    editingId = null;
    renderAll();
    showToast("Сохранено");
  }

  function deleteCustomAI() {
    if (!editingId) return;
    state.custom = state.custom.filter(x => x.id !== editingId);
    state.favs = state.favs.filter(x => x !== editingId);
    delete state.notes[editingId];
    persistState();
    $("addModal").classList.remove("open");
    editingId = null;
    renderAll();
    showToast("Удалено");
  }

  // --- Backup JSON ---
  function openBackupModal() {
    $("backupArea").value = JSON.stringify({
      version: 2,
      custom: state.custom,
      favs: state.favs,
      notes: state.notes,
      recent: state.recent,
      stats: state.stats
    }, null, 2);
    $("backupModal").classList.add("open");
  }

  function importBackup() {
    try {
      const parsed = JSON.parse($("backupArea").value.trim());
      applyStateObject(parsed, true);
      persistState();
      $("backupModal").classList.remove("open");
      renderAll();
      showToast("Импорт выполнен");
    } catch (_) {
      showToast("Ошибка: некорректный JSON");
    }
  }

  // --- Events ---
  $("chatBanner").addEventListener("click", () => {
    if (window.AndroidBridge && window.AndroidBridge.openUnifiedChat) {
      window.AndroidBridge.openUnifiedChat();
    } else {
      showToast("Единый чат доступен в APK");
    }
  });

  $("btnPrompts").addEventListener("click", () => {
    if (window.AndroidBridge && window.AndroidBridge.openPrompts) window.AndroidBridge.openPrompts();
    else showToast("Промпты доступны в APK");
  });

  $("btnSettings").addEventListener("click", () => {
    if (window.AndroidBridge && window.AndroidBridge.openSettings) window.AndroidBridge.openSettings();
    else showToast("Настройки доступны в APK");
  });

  $("btnRandom").addEventListener("click", () => {
    const pool = getAllAIs().filter(ai => matchFilters(ai, false));
    if (!pool.length) {
      showToast("Нет сервисов под текущий фильтр");
      return;
    }
    const pick = pool[Math.floor(Math.random() * pool.length)];
    openDetailSheet(pick);
  });

  $("btnViewToggle").addEventListener("click", () => {
    ui.listMode = !ui.listMode;
    renderAll();
  });

  $("categoryChips").addEventListener("click", (e) => {
    const btn = e.target.closest(".chip");
    if (!btn) return;
    ui.cat = btn.dataset.cat;
    renderAll();
  });

  $("quickFilterChips").addEventListener("click", (e) => {
    const btn = e.target.closest(".fchip");
    if (!btn) return;
    const k = btn.dataset.qf;
    if (k === "p_free") ui.pricing = ui.pricing === "free" ? "all" : "free";
    else if (k === "p_freemium") ui.pricing = ui.pricing === "freemium" ? "all" : "freemium";
    else if (k === "p_paid") ui.pricing = ui.pricing === "paid" ? "all" : "paid";
    else if (k === "a_noreg") ui.auth = ui.auth === "noreg" ? "all" : "noreg";
    else if (k === "a_reg") ui.auth = ui.auth === "reg" ? "all" : "reg";
    else if (k === "a_oauth") ui.auth = ui.auth === "oauth" ? "all" : "oauth";
    else if (k === "f_oss") ui.onlyOss = !ui.onlyOss;
    else if (k === "f_ru") ui.onlyRu = !ui.onlyRu;
    else if (k === "f_mob") ui.onlyMobile = !ui.onlyMobile;
    renderAll();
  });

  $("statsRow").addEventListener("click", (e) => {
    const pill = e.target.closest(".stat-pill");
    if (!pill) return;
    const k = pill.dataset.quickStat;
    if (k === "free") ui.pricing = ui.pricing === "free" ? "all" : "free";
    else if (k === "freemium") ui.pricing = ui.pricing === "freemium" ? "all" : "freemium";
    else if (k === "paid") ui.pricing = ui.pricing === "paid" ? "all" : "paid";
    else if (k === "noreg") ui.auth = ui.auth === "noreg" ? "all" : "noreg";
    renderAll();
  });

  $("recentRow").addEventListener("click", (e) => {
    const btn = e.target.closest(".quick-pill");
    if (!btn) return;
    const item = state.recent[Number(btn.dataset.recent)];
    if (!item) return;
    const full = getAllAIs().find(x => x.id === item.id) || item;
    openAI(full, "webview");
  });

  $("btnClearRecent").addEventListener("click", () => {
    state.recent = [];
    persistState();
    renderRecent();
  });

  $("searchInput").addEventListener("input", renderAll);
  $("searchClear").addEventListener("click", () => { $("searchInput").value = ""; renderAll(); });
  $("btnResetFilters").addEventListener("click", resetAllFilters);
  $("btnEmptyReset").addEventListener("click", resetAllFilters);
  $("btnFilterSheet").addEventListener("click", openFilterSheet);

  // Filter Sheet controls
  $("fltPricing").addEventListener("click", (e) => {
    const b = e.target.closest(".opt-btn");
    if (!b) return;
    ui.pricing = b.dataset.val;
    syncFilterSheetUI();
    renderAll();
  });
  $("fltAuth").addEventListener("click", (e) => {
    const b = e.target.closest(".opt-btn");
    if (!b) return;
    ui.auth = b.dataset.val;
    syncFilterSheetUI();
    renderAll();
  });
  $("fltSort").addEventListener("click", (e) => {
    const b = e.target.closest(".opt-btn");
    if (!b) return;
    ui.sort = b.dataset.val;
    syncFilterSheetUI();
    renderAll();
  });
  $("fltExtra").addEventListener("click", (e) => {
    const b = e.target.closest(".opt-btn");
    if (!b) return;
    const flag = b.dataset.flag;
    ui[flag] = !ui[flag];
    syncFilterSheetUI();
    renderAll();
  });
  $("btnSheetResetFilters").addEventListener("click", () => { resetAllFilters(); syncFilterSheetUI(); });
  $("btnSheetApplyFilters").addEventListener("click", () => { $("filterModal").classList.remove("open"); });

  // Grid click & long-press
  $("grid").addEventListener("click", (e) => {
    const actionBtn = e.target.closest("[data-action]");
    const card = e.target.closest(".card");
    if (!card) return;
    const ai = getAllAIs().find(x => x.id === card.dataset.id);
    if (!ai) return;

    if (actionBtn) {
      e.stopPropagation();
      const act = actionBtn.dataset.action;
      if (act === "fav") toggleFav(ai.id);
      else if (act === "chrome") openAI(ai, "chrome");
      else if (act === "detail") openDetailSheet(ai);
      return;
    }
    openAI(ai, "webview");
  });

  $("grid").addEventListener("touchstart", (e) => {
    const card = e.target.closest(".card");
    if (!card || e.target.closest("[data-action]")) return;
    const ai = getAllAIs().find(x => x.id === card.dataset.id);
    if (!ai) return;
    pressTimer = setTimeout(() => { openDetailSheet(ai); }, 520);
  }, { passive: true });
  $("grid").addEventListener("touchend", () => clearTimeout(pressTimer), { passive: true });
  $("grid").addEventListener("touchmove", () => clearTimeout(pressTimer), { passive: true });

  // Detail modal buttons
  $("detailFavBtn").addEventListener("click", () => {
    if (!detailId) return;
    toggleFav(detailId);
    const isFav = getFavSet().has(detailId);
    $("detailFavBtn").textContent = isFav ? "★" : "☆";
    $("detailFavBtn").classList.toggle("fav", isFav);
  });
  $("detailOpenBtn").addEventListener("click", () => {
    saveDetailNote();
    const ai = getAllAIs().find(x => x.id === detailId);
    $("detailModal").classList.remove("open");
    if (ai) openAI(ai, "webview");
  });
  $("detailDesktopBtn").addEventListener("click", () => {
    saveDetailNote();
    const ai = getAllAIs().find(x => x.id === detailId);
    $("detailModal").classList.remove("open");
    if (ai) openAI(ai, "desktop");
  });
  $("detailChromeBtn").addEventListener("click", () => {
    saveDetailNote();
    const ai = getAllAIs().find(x => x.id === detailId);
    $("detailModal").classList.remove("open");
    if (ai) openAI(ai, "chrome");
  });
  $("detailCopyBtn").addEventListener("click", () => {
    const ai = getAllAIs().find(x => x.id === detailId);
    if (!ai) return;
    if (window.AndroidBridge) window.AndroidBridge.copyText(ai.url);
    else if (navigator.clipboard) navigator.clipboard.writeText(ai.url);
    showToast("Ссылка скопирована");
  });
  $("detailEditBtn").addEventListener("click", () => {
    const ai = getAllAIs().find(x => x.id === detailId);
    $("detailModal").classList.remove("open");
    if (ai && ai.custom) openAddModal(ai);
  });
  $("detailCloseBtn").addEventListener("click", () => {
    saveDetailNote();
    $("detailModal").classList.remove("open");
    renderAll();
  });

  // Add / Edit modal
  $("btnAdd").addEventListener("click", () => openAddModal(null));
  $("btnCancelAdd").addEventListener("click", () => { editingId = null; $("addModal").classList.remove("open"); });
  $("btnSaveAdd").addEventListener("click", saveCustomAI);
  $("btnDeleteCustom").addEventListener("click", deleteCustomAI);

  // Backup modal
  $("btnBackup").addEventListener("click", openBackupModal);
  $("btnCloseBackup").addEventListener("click", () => $("backupModal").classList.remove("open"));
  $("btnImportBackup").addEventListener("click", importBackup);
  $("btnCopyBackup").addEventListener("click", () => {
    const txt = $("backupArea").value;
    if (window.AndroidBridge) window.AndroidBridge.copyText(txt);
    else if (navigator.clipboard) navigator.clipboard.writeText(txt);
    showToast("JSON скопирован");
  });

  // Close backdrops on outer tap
  ["filterModal", "detailModal", "addModal", "backupModal"].forEach(id => {
    $(id).addEventListener("click", (e) => {
      if (e.target === $(id)) {
        if (id === "detailModal") { saveDetailNote(); renderAll(); }
        $(id).classList.remove("open");
      }
    });
  });

  loadLocalFallback();
  renderAll();
})();
