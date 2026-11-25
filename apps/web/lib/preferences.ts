export const languages = [
  { code: "en", name: "English", nativeName: "English", direction: "ltr" },
  { code: "zh-CN", name: "Chinese (Simplified)", nativeName: "简体中文", direction: "ltr" },
  { code: "hi", name: "Hindi", nativeName: "हिन्दी", direction: "ltr" },
  { code: "es", name: "Spanish", nativeName: "Español", direction: "ltr" },
  { code: "ar", name: "Arabic", nativeName: "العربية", direction: "rtl" },
  { code: "fr", name: "French", nativeName: "Français", direction: "ltr" },
  { code: "bn", name: "Bengali", nativeName: "বাংলা", direction: "ltr" },
  { code: "pt", name: "Portuguese", nativeName: "Português", direction: "ltr" },
  { code: "ru", name: "Russian", nativeName: "Русский", direction: "ltr" },
  { code: "id", name: "Indonesian", nativeName: "Bahasa Indonesia", direction: "ltr" },
] as const;

export type LanguageCode = typeof languages[number]["code"];
export type ThemeMode = "system" | "light" | "dark";

const english = {
  overview: "Overview",
  homes: "Homes",
  roommates: "Roommates",
  messages: "Messages",
  profile: "Profile",
  properties: "Properties",
  listings: "Listings",
  inquiries: "Inquiries",
  settings: "Settings",
  mobileHome: "Home",
  mobileSearch: "Search",
  mobileMates: "Mates",
  mobileChats: "Chats",
  mobileUnits: "Units",
  mobileLeads: "Leads",
  student: "Student",
  manager: "Property manager",
  switchWorkspace: "Switch workspace",
  studentWorkspace: "Student workspace",
  managerWorkspace: "Manager workspace",
  notifications: "Notifications",
  signOut: "Sign out",
  settingsEyebrow: "Language and appearance",
  settingsTitle: "Make Cribby yours.",
  settingsCopy: "Choose how Cribby looks and reads on this device.",
  appearance: "Appearance",
  appearanceCopy: "Use your device setting or keep Cribby in light or dark mode.",
  theme: "Color mode",
  system: "System",
  light: "Light",
  dark: "Dark",
  language: "Language",
  languageCopy: "Navigation and account controls update immediately.",
  preferenceStorage: "Preferences stay on this device and never enter your account data.",
  preview: "Preview",
  previewTitle: "A calmer housing search.",
  previewCopy: "Clear choices, comfortable contrast, and no hidden navigation.",
  activeChoice: "Active",
  account: "Account",
  security: "Security",
} as const;

export type TranslationKey = keyof typeof english;

const translations: Record<LanguageCode, Record<TranslationKey, string>> = {
  en: english,
  "zh-CN": {
    overview: "概览", homes: "房源", roommates: "室友", messages: "消息", profile: "个人资料", properties: "房产", listings: "房源列表", inquiries: "咨询", settings: "设置",
    mobileHome: "首页", mobileSearch: "搜索", mobileMates: "室友", mobileChats: "聊天", mobileUnits: "房产", mobileLeads: "咨询",
    student: "学生", manager: "房产经理", switchWorkspace: "切换工作区", studentWorkspace: "学生工作区", managerWorkspace: "经理工作区", notifications: "通知", signOut: "退出登录",
    settingsEyebrow: "语言与外观", settingsTitle: "打造你的 Cribby。", settingsCopy: "选择 Cribby 在此设备上的显示方式和语言。", appearance: "外观", appearanceCopy: "跟随设备设置，或固定使用浅色或深色模式。", theme: "颜色模式", system: "跟随系统", light: "浅色", dark: "深色", language: "语言", languageCopy: "导航和账户控件会立即更新。", preferenceStorage: "偏好仅保存在此设备，不会写入账户数据。", preview: "预览", previewTitle: "更从容地寻找住房。", previewCopy: "选择清晰、对比舒适，导航一目了然。", activeChoice: "已启用", account: "账户", security: "安全",
  },
  hi: {
    overview: "अवलोकन", homes: "घर", roommates: "रूममेट", messages: "संदेश", profile: "प्रोफ़ाइल", properties: "संपत्तियाँ", listings: "लिस्टिंग", inquiries: "पूछताछ", settings: "सेटिंग्स",
    mobileHome: "होम", mobileSearch: "खोज", mobileMates: "साथी", mobileChats: "चैट", mobileUnits: "संपत्ति", mobileLeads: "लीड",
    student: "छात्र", manager: "प्रॉपर्टी मैनेजर", switchWorkspace: "वर्कस्पेस बदलें", studentWorkspace: "छात्र वर्कस्पेस", managerWorkspace: "मैनेजर वर्कस्पेस", notifications: "सूचनाएँ", signOut: "साइन आउट",
    settingsEyebrow: "भाषा और रूप", settingsTitle: "Cribby को अपना बनाएँ।", settingsCopy: "इस डिवाइस पर Cribby के रूप और भाषा को चुनें।", appearance: "रूप", appearanceCopy: "डिवाइस सेटिंग का उपयोग करें या हल्का/गहरा मोड चुनें।", theme: "रंग मोड", system: "सिस्टम", light: "हल्का", dark: "गहरा", language: "भाषा", languageCopy: "नेविगेशन और खाता नियंत्रण तुरंत बदलते हैं।", preferenceStorage: "पसंद केवल इस डिवाइस पर रहती है और खाते के डेटा में नहीं जाती।", preview: "पूर्वावलोकन", previewTitle: "घर की शांत खोज।", previewCopy: "स्पष्ट विकल्प, आरामदायक कंट्रास्ट और खुला नेविगेशन।", activeChoice: "सक्रिय", account: "खाता", security: "सुरक्षा",
  },
  es: {
    overview: "Resumen", homes: "Viviendas", roommates: "Compañeros", messages: "Mensajes", profile: "Perfil", properties: "Propiedades", listings: "Anuncios", inquiries: "Consultas", settings: "Ajustes",
    mobileHome: "Inicio", mobileSearch: "Buscar", mobileMates: "Compañeros", mobileChats: "Chats", mobileUnits: "Unidades", mobileLeads: "Contactos",
    student: "Estudiante", manager: "Administrador", switchWorkspace: "Cambiar espacio", studentWorkspace: "Espacio de estudiante", managerWorkspace: "Espacio de administrador", notifications: "Notificaciones", signOut: "Cerrar sesión",
    settingsEyebrow: "Idioma y apariencia", settingsTitle: "Haz tuyo Cribby.", settingsCopy: "Elige cómo se ve y se lee Cribby en este dispositivo.", appearance: "Apariencia", appearanceCopy: "Usa el ajuste del dispositivo o el modo claro u oscuro.", theme: "Modo de color", system: "Sistema", light: "Claro", dark: "Oscuro", language: "Idioma", languageCopy: "La navegación y los controles de cuenta se actualizan al instante.", preferenceStorage: "Las preferencias permanecen en este dispositivo y no entran en los datos de tu cuenta.", preview: "Vista previa", previewTitle: "Una búsqueda de vivienda más tranquila.", previewCopy: "Opciones claras, contraste cómodo y navegación visible.", activeChoice: "Activo", account: "Cuenta", security: "Seguridad",
  },
  ar: {
    overview: "نظرة عامة", homes: "المساكن", roommates: "زملاء السكن", messages: "الرسائل", profile: "الملف الشخصي", properties: "العقارات", listings: "القوائم", inquiries: "الاستفسارات", settings: "الإعدادات",
    mobileHome: "الرئيسية", mobileSearch: "بحث", mobileMates: "الزملاء", mobileChats: "الدردشة", mobileUnits: "العقارات", mobileLeads: "الطلبات",
    student: "طالب", manager: "مدير عقارات", switchWorkspace: "تبديل مساحة العمل", studentWorkspace: "مساحة الطالب", managerWorkspace: "مساحة المدير", notifications: "الإشعارات", signOut: "تسجيل الخروج",
    settingsEyebrow: "اللغة والمظهر", settingsTitle: "اجعل Cribby مناسبًا لك.", settingsCopy: "اختر مظهر ولغة Cribby على هذا الجهاز.", appearance: "المظهر", appearanceCopy: "استخدم إعداد الجهاز أو اختر الوضع الفاتح أو الداكن.", theme: "نمط الألوان", system: "النظام", light: "فاتح", dark: "داكن", language: "اللغة", languageCopy: "تتحدث عناصر التنقل والحساب فورًا.", preferenceStorage: "تبقى التفضيلات على هذا الجهاز ولا تدخل ضمن بيانات حسابك.", preview: "معاينة", previewTitle: "بحث أكثر هدوءًا عن السكن.", previewCopy: "خيارات واضحة وتباين مريح وتنقل ظاهر.", activeChoice: "نشط", account: "الحساب", security: "الأمان",
  },
  fr: {
    overview: "Aperçu", homes: "Logements", roommates: "Colocataires", messages: "Messages", profile: "Profil", properties: "Biens", listings: "Annonces", inquiries: "Demandes", settings: "Réglages",
    mobileHome: "Accueil", mobileSearch: "Recherche", mobileMates: "Colocs", mobileChats: "Discussions", mobileUnits: "Biens", mobileLeads: "Demandes",
    student: "Étudiant", manager: "Gestionnaire", switchWorkspace: "Changer d’espace", studentWorkspace: "Espace étudiant", managerWorkspace: "Espace gestionnaire", notifications: "Notifications", signOut: "Se déconnecter",
    settingsEyebrow: "Langue et apparence", settingsTitle: "Personnalisez Cribby.", settingsCopy: "Choisissez l’apparence et la langue de Cribby sur cet appareil.", appearance: "Apparence", appearanceCopy: "Suivez le réglage de l’appareil ou choisissez le mode clair ou sombre.", theme: "Mode de couleur", system: "Système", light: "Clair", dark: "Sombre", language: "Langue", languageCopy: "La navigation et les commandes du compte sont mises à jour immédiatement.", preferenceStorage: "Les préférences restent sur cet appareil et ne sont jamais ajoutées aux données du compte.", preview: "Aperçu", previewTitle: "Une recherche de logement plus sereine.", previewCopy: "Des choix clairs, un contraste confortable et une navigation visible.", activeChoice: "Actif", account: "Compte", security: "Sécurité",
  },
  bn: {
    overview: "সারসংক্ষেপ", homes: "বাসা", roommates: "রুমমেট", messages: "বার্তা", profile: "প্রোফাইল", properties: "সম্পত্তি", listings: "তালিকা", inquiries: "অনুসন্ধান", settings: "সেটিংস",
    mobileHome: "হোম", mobileSearch: "খুঁজুন", mobileMates: "রুমমেট", mobileChats: "চ্যাট", mobileUnits: "সম্পত্তি", mobileLeads: "আগ্রহী",
    student: "শিক্ষার্থী", manager: "সম্পত্তি ব্যবস্থাপক", switchWorkspace: "ওয়ার্কস্পেস বদলান", studentWorkspace: "শিক্ষার্থী ওয়ার্কস্পেস", managerWorkspace: "ব্যবস্থাপক ওয়ার্কস্পেস", notifications: "বিজ্ঞপ্তি", signOut: "সাইন আউট",
    settingsEyebrow: "ভাষা ও রূপ", settingsTitle: "Cribby-কে নিজের মতো করুন।", settingsCopy: "এই ডিভাইসে Cribby-এর রূপ ও ভাষা বেছে নিন।", appearance: "রূপ", appearanceCopy: "ডিভাইসের সেটিং ব্যবহার করুন বা হালকা/গাঢ় মোড রাখুন।", theme: "রঙের মোড", system: "সিস্টেম", light: "হালকা", dark: "গাঢ়", language: "ভাষা", languageCopy: "নেভিগেশন ও অ্যাকাউন্ট নিয়ন্ত্রণ সঙ্গে সঙ্গে বদলে যায়।", preferenceStorage: "পছন্দ শুধু এই ডিভাইসে থাকে এবং অ্যাকাউন্ট ডেটায় যায় না।", preview: "প্রিভিউ", previewTitle: "আরও শান্তভাবে বাসা খুঁজুন।", previewCopy: "স্পষ্ট পছন্দ, আরামদায়ক কনট্রাস্ট ও দৃশ্যমান নেভিগেশন।", activeChoice: "সক্রিয়", account: "অ্যাকাউন্ট", security: "নিরাপত্তা",
  },
  pt: {
    overview: "Visão geral", homes: "Moradias", roommates: "Colegas", messages: "Mensagens", profile: "Perfil", properties: "Imóveis", listings: "Anúncios", inquiries: "Consultas", settings: "Definições",
    mobileHome: "Início", mobileSearch: "Pesquisar", mobileMates: "Colegas", mobileChats: "Conversas", mobileUnits: "Imóveis", mobileLeads: "Contatos",
    student: "Estudante", manager: "Gestor de imóveis", switchWorkspace: "Mudar espaço", studentWorkspace: "Espaço do estudante", managerWorkspace: "Espaço do gestor", notifications: "Notificações", signOut: "Sair",
    settingsEyebrow: "Idioma e aparência", settingsTitle: "Personalize o Cribby.", settingsCopy: "Escolha a aparência e o idioma do Cribby neste dispositivo.", appearance: "Aparência", appearanceCopy: "Use a definição do dispositivo ou mantenha o modo claro ou escuro.", theme: "Modo de cor", system: "Sistema", light: "Claro", dark: "Escuro", language: "Idioma", languageCopy: "A navegação e os controles da conta são atualizados imediatamente.", preferenceStorage: "As preferências ficam neste dispositivo e não entram nos dados da conta.", preview: "Pré-visualização", previewTitle: "Uma busca por moradia mais tranquila.", previewCopy: "Escolhas claras, contraste confortável e navegação visível.", activeChoice: "Ativo", account: "Conta", security: "Segurança",
  },
  ru: {
    overview: "Обзор", homes: "Жильё", roommates: "Соседи", messages: "Сообщения", profile: "Профиль", properties: "Объекты", listings: "Объявления", inquiries: "Запросы", settings: "Настройки",
    mobileHome: "Главная", mobileSearch: "Поиск", mobileMates: "Соседи", mobileChats: "Чаты", mobileUnits: "Объекты", mobileLeads: "Запросы",
    student: "Студент", manager: "Управляющий", switchWorkspace: "Сменить пространство", studentWorkspace: "Пространство студента", managerWorkspace: "Пространство управляющего", notifications: "Уведомления", signOut: "Выйти",
    settingsEyebrow: "Язык и оформление", settingsTitle: "Настройте Cribby под себя.", settingsCopy: "Выберите оформление и язык Cribby на этом устройстве.", appearance: "Оформление", appearanceCopy: "Используйте настройки устройства или выберите светлый либо тёмный режим.", theme: "Цветовой режим", system: "Системный", light: "Светлый", dark: "Тёмный", language: "Язык", languageCopy: "Навигация и элементы аккаунта обновятся сразу.", preferenceStorage: "Настройки остаются на этом устройстве и не входят в данные аккаунта.", preview: "Предпросмотр", previewTitle: "Более спокойный поиск жилья.", previewCopy: "Понятный выбор, комфортный контраст и открытая навигация.", activeChoice: "Активно", account: "Аккаунт", security: "Безопасность",
  },
  id: {
    overview: "Ringkasan", homes: "Hunian", roommates: "Teman sekamar", messages: "Pesan", profile: "Profil", properties: "Properti", listings: "Daftar", inquiries: "Pertanyaan", settings: "Pengaturan",
    mobileHome: "Beranda", mobileSearch: "Cari", mobileMates: "Teman", mobileChats: "Obrolan", mobileUnits: "Properti", mobileLeads: "Prospek",
    student: "Mahasiswa", manager: "Manajer properti", switchWorkspace: "Ganti ruang kerja", studentWorkspace: "Ruang mahasiswa", managerWorkspace: "Ruang manajer", notifications: "Notifikasi", signOut: "Keluar",
    settingsEyebrow: "Bahasa dan tampilan", settingsTitle: "Jadikan Cribby milik Anda.", settingsCopy: "Pilih tampilan dan bahasa Cribby di perangkat ini.", appearance: "Tampilan", appearanceCopy: "Ikuti pengaturan perangkat atau gunakan mode terang maupun gelap.", theme: "Mode warna", system: "Sistem", light: "Terang", dark: "Gelap", language: "Bahasa", languageCopy: "Navigasi dan kontrol akun langsung diperbarui.", preferenceStorage: "Preferensi hanya tersimpan di perangkat ini dan tidak masuk ke data akun.", preview: "Pratinjau", previewTitle: "Pencarian hunian yang lebih tenang.", previewCopy: "Pilihan jelas, kontras nyaman, dan navigasi selalu terlihat.", activeChoice: "Aktif", account: "Akun", security: "Keamanan",
  },
};

export function translate(language: LanguageCode, key: TranslationKey) {
  return translations[language]?.[key] ?? english[key];
}

export function isLanguageCode(value: string): value is LanguageCode {
  return languages.some((language) => language.code === value);
}

export function languageDirection(language: LanguageCode) {
  return languages.find((item) => item.code === language)?.direction ?? "ltr";
}
