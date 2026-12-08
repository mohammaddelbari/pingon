# پینگو (Pingo) — ابزار حرفه‌ای پینگ و مدیریت شبکه

**پینگو** یک اپلیکیشن بومی اندروید به زبان **فارسی** با رابط کاربری کاملاً **راست‌به‌چپ (RTL)** و فونت رسمی **وزیرمتن (Vazirmatn)** است که با **Kotlin**، **Jetpack Compose (Material 3)** و معماری **MVVM + Clean Architecture** پیاده‌سازی شده است.

---

## امکانات و ویژگی‌ها

### ۱. صفحه اصلی (پینگ)
- ورودی آدرس IP (پشتیبانی از **IPv4** و **IPv6**) یا نام دامنه با اعتبارسنجی دقیق و میانبر میزبان‌های پرکاربرد
- دکمه بزرگ شروع/توقف پینگ با شیب رنگی مدرن و قابلیت لغو آنی (Coroutine Cancellation)
- **تنظیمات پیشرفته باز و بسته شونده**:
  - تعداد بسته‌ها (۱ تا ۱۰۰، پیش‌فرض ۴)
  - اندازه بسته (۳۲ تا ۶۵۵۰۰ بایت، پیش‌فرض ۵۶)
  - فاصله بین بسته‌ها (۰٫۲ تا ۵ ثانیه)
  - مهلت پاسخ (۱ تا ۳۰ ثانیه)
  - اجرا در پس‌زمینه (Foreground Service) و نمایش در نوار وضعیت
- نمایش زنده نتایج هر بسته (شماره، زمان پاسخ، TTL، وضعیت) با رنگ‌بندی کیفیت تأخیر (سبز، زرد، قرمز) و انیمیشن ورود
- کارت آمار خلاصه در پایین صفحه همراه با نمودار **Sparkline**: میانگین، کمینه/بیشینه، ارسالی/دریافتی/ازدست‌رفته، درصد اتلاف و جیتر (نوسان)
- ذخیره خودکار آخرین تنظیمات پینگ با **DataStore Preferences** و ذخیره خودکار نتایج در **Room Database**

### ۲. تاریخچه و آمار میزبان‌ها
- **تب تاریخچه**: فهرست تمامی جلسات پینگ با تاریخ و ساعت شمسی (جلالی)، ارقام فارسی، جستجو، فیلتر بر اساس تاریخ و موفقیت، حذف تکی یا پاکسازی کلی و صفحه جزئیات کامل هر جلسه
- **تب آمار میزبان‌ها**: نمودار روند میانگین زمان پاسخ هر میزبان، آمار تجمعی (میانگین کل، بهترین، بدترین، تعداد آزمون‌ها) و **مقایسه هم‌زمان دو میزبان** روی نمودار مشترک

### ۳. خلاصه و اطلاعات شبکه
- نمایش زنده نوع شبکه (وای‌فای، داده همراه، اترنت، VPN، بدون اتصال)، نام شبکه (SSID)، وضعیت اتصال، آدرس‌های IPv4 و IPv6 دستگاه، Gateway، سرورهای DNS و قدرت سیگنال وای‌فای (dBm و نمودار میله‌ای)
- به‌روزرسانی دستی و **به‌روزرسانی خودکار** در زمان تغییر شبکه (`ConnectivityManager.NetworkCallback`)
- امکان کپی سریع آدرس‌ها و پینگ مستقیم دروازه (Gateway) یا DNS
- پایش دوره‌ای شبکه در پس‌زمینه با **WorkManager**

### ۴. اعلان‌ها و نوار وضعیت (NotificationCompat)
- سه کانال اعلان مجزا: اجرای پینگ در پس‌زمینه، تکمیل پینگ و هشدارهای شبکه
- اعلان دائمی زنده هنگام اجرا همراه با دکمه **توقف** مستقیم در نوار وضعیت
- اعلان تکمیل با قابلیت لمس و باز کردن مستقیم صفحه جزئیات نتایج
- اعلان هشدار در صورت قطع اتصال شبکه یا اتلاف بیش از ۵۰٪ بسته‌ها

---

## ساختار پروژه

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # اکتیویتی اصلی با Edge-to-Edge و RTL
├── PingoApplication.kt              # مقداردهی AppContainer و کانال‌های اعلان
├── ui/theme/                        # Color، Type (وزیرمتن)، Theme (روشن/تاریک/Material You)
└── pingo/
    ├── di/                          # AppContainer (تزریق وابستگی دستی)
    ├── data/
    │   ├── local/                   # Room: PingEntities، PingDao، PingoDatabase
    │   ├── preferences/             # SettingsDataStore (DataStore Preferences)
    │   ├── network/                 # NetworkInfoProvider (ConnectivityManager & WifiManager)
    │   └── repository/              # PingRepository
    ├── domain/
    │   ├── model/                   # مدل‌های دامنه (PingConfig، NetworkInfo، ...)
    │   └── usecase/                 # ExecutePingUseCase و ComputePingStatsUseCase
    ├── notification/                # NotificationHelper (سه کانال اعلان مجزا)
    ├── service/                     # PingForegroundService و ScheduledPingWorker
    ├── presentation/
    │   ├── navigation/              # ناوبری ۳ تبی واکنش‌گرا (NavigationBar / NavigationRail)
    │   ├── components/              # نمودارهای Canvas، کارت‌ها و دکمه‌های گرادیانی
    │   ├── ping/                    # PingScreen و PingViewModel
    │   ├── history/                 # HistoryScreen، SessionDetailScreen و HistoryViewModel
    │   ├── network/                 # NetworkScreen و NetworkViewModel
    │   └── settings/                # SettingsScreen و SettingsViewModel
    └── util/                        # PersianUtils (ارقام فارسی و تقویم شمسی) و HostValidator
```

---

## راهنمای افزودن و مدیریت فونت وزیرمتن (Vazirmatn)

فونت رسمی **وزیرمتن (Vazirmatn — مجوز OFL)** در سه وزن `Regular`، `Medium` و `Bold` به‌صورت آماده در پروژه قرار گرفته است:

- `app/src/main/res/font/vazirmatn_regular.ttf`
- `app/src/main/res/font/vazirmatn_medium.ttf`
- `app/src/main/res/font/vazirmatn_bold.ttf`

در صورت نیاز به به‌روزرسانی دستی فونت از مخزن رسمی:
1. فایل‌های `.ttf` وزن‌های Regular، Medium و Bold را از مخزن رسمی [rastikerdar/vazirmatn](https://github.com/rastikerdar/vazirmatn) دریافت کنید.
2. نام فایل‌ها را به حروف کوچک و زیرخط (`vazirmatn_regular.ttf`، `vazirmatn_medium.ttf`، `vazirmatn_bold.ttf`) تغییر داده و در پوشه `app/src/main/res/font/` قرار دهید.
3. تعریف `VazirmatnFontFamily` در فایل `app/src/main/java/com/example/ui/theme/Type.kt` به‌صورت خودکار آن‌ها را در کل تایپوگرافی Material 3 اعمال می‌کند.

---

## نصب و اجرا

1. پروژه را در Android Studio (نسخه Ladybug یا جدیدتر) باز کنید یا از طریق خط فرمان اجرا نمایید.
2. جهت ساخت نسخه دیباگ:
   ```bash
   ./gradlew assembleDebug
   ```
3. برای اجرای تست‌های محلی JVM:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
