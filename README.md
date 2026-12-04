# محرر القنوات — Channel Editor

تطبيق أندرويد لتعديل ملفات قنوات أجهزة الاستقبال (الرسيفر): تعريب أسماء القنوات، ترتيبها حسب الفئة، وحذف قنوات الاختبار.

An Android app for editing satellite receiver channel files: Arabizing channel names, sorting channels by category, and removing test channels.

---

## Screenshots

| | | |
|:--:|:--:|:--:|
| ![Start screen](docs/screenshots/01-home.jpg)<br>**Start screen**<br>The «الإصدار 23» badge, and one button to pick a channel file | ![File summary](docs/screenshots/02-file-summary.jpg)<br>**File summary**<br>762 TV, 133 radio, 45 favourites, 88 encrypted, 1 satellite, 895 channels | ![Editing tools](docs/screenshots/03-tools-1.jpg)<br>**Editing tools**<br>The first part of the tools list |
| ![Editing tools, full list](docs/screenshots/04-tools-2.jpg)<br>**Editing tools, full list**<br>Every tool in one scroll | ![Before Arabization](docs/screenshots/05-channels-english.jpg)<br>**Before Arabization**<br>Original English names, with move buttons on every row | ![Smart Arabize](docs/screenshots/06-arabic-dialog-658.jpg)<br>**Smart Arabize**<br>658 names selected in the review dialog |
| ![Smart Arabize, all](docs/screenshots/07-arabic-dialog-884.jpg)<br>**Smart Arabize, all**<br>884 names selected, the whole file | ![After Arabization](docs/screenshots/08-channels-arabic.jpg)<br>**After Arabization**<br>Arabic names, Arabic categories, and the undo bar | ![Edit channel](docs/screenshots/09-edit-channel.jpg)<br>**Edit channel**<br>Name, favourite lists, save and delete |
| ![Category picker](docs/screenshots/10-category-picker.jpg)<br>**Category picker**<br>Pick the category for a channel | ![File type check](docs/screenshots/11-file-type.jpg)<br>**File type check**<br>895 channels, Normal DK-OTP, 1 satellite, 148 transponders |  |
---

## بالعربي

### ما يفعله التطبيق

- يفتح ملفات قنوات أجهزة الاستقبال ويعدّلها ثم يحفظها بنفس بنية الملف الأصلي: ملفات Sunplus Dk `db15` بصيغة `.bin` (يكتشف تخطيط الملف من طوله)، وملفات `.sdx`، وقوائم القنوات `.chl`، وقواعد بيانات SQLite (`program_table`).
- **تعريب أسماء القنوات**: قاموس كلمات عربية (الرسالة، طيبة، الصعيد، السعيدة، العيلة، وسط البلد…)، وقراءة الأرقام الإنجليزية داخل الكلمة كحروف عربية (3 = ع، 7 = ح، 5 = خ، 2 = ء، 6 = ط، 9 = ص)، ونهاية الاسم بالة (ة) في مواضعها.
- **كشيدة** مضبوطة لملء فراغ الاسم حتى 40 حرفا كحد أقصى، بدون كشيدة زائدة في آخر الاسم.
- **علامة HD**: تبقى بعد الاسم بعد التعريب، وبأشكال تختارها من قائمة: `HD` (الافتراضي)، `[HD]`، `(HD)`، `*HD*`.
- **ترتيب حسب الفئة**: قرآن ودين، أخبار، رياضة، أطفال، أفلام، مسلسلات ودراما، موسيقى، منوعات، راديو (الراديو آخر الترتيب دائما).
- **ترتيب الفئات كما تحب**: في شاشة «ترتيب حسب الفئة» لكل فئة سهمان ▲ ▼ لتحريكها، والترتيب يُحفظ في الهاتف ويُستخدم عند الترتيب.
- **حذف قنوات الاختبار**.
- واجهة عربية بالكامل.

### التثبيت

1. نزّل ملف APK من صفحة [Releases](../../releases) في هذا المستودع.
2. على الهاتف: الإعدادات ← التطبيقات ← الوصول الخاص (أو «تثبيت تطبيقات غير معروفة») ← اسمح للمتصفح أو مدير الملفات الذي ستفتح منه الملف.
3. افتح ملف APK واضغط «تثبيت». قد يظهر تحذير من Play Protect لأن التطبيق غير منشور على Google Play، اختر «تثبيت على أي حال».

### قبل أن تكتب على ملفك

- **خذ نسخة من ملف القنوات قبل أي تعديل.** التطبيق يحفظ بنفس البنية، لكن النسخة الاحتياطية تحميك من أي خطأ.
- أسماء القنوات المشكوك فيها تُترك بالإنجليزية وتظهر في قائمة منفصلة؛ علّم عليها لتُعرَّب عند التطبيق.

### حدود معروفة (بصراحة)

- التطبيق جُرّب على هاتف المطوّر فقط، ولم يُجرَّب على محاكي، وبعض شاشات آخر إصدار لم يرها المطوّر على شاشة هاتف حقيقية.
- التعديل مضمون على ملفات Sunplus Dk التي جُرّبت؛ الشرائح الأخرى غير مؤكدة.
- لا يوفّر التطبيق علامة HD بحروف مزخرفة (مثل ᴴᴰ) لأن خط الرسيفر غير مؤكد في عرضها؛ الأشكال المتاحة هي النص العادي بين أقواس أو نجوم.
- التطبيق يستخدم الإنترنت لشيئين فقط: فحص التحديث عند فتحه (اختياري)، وزرار «ملفات القنوات» اللي بيجيب قائمة الملفات من المصدر العام. لا يجمع أي بيانات ولا يحتاج حساب.

### البناء من المصدر

المشروع بدون Gradle: جافا خام + `aapt2` + `d8` + `apksigner`.
المتطلبات: JDK 17، وAndroid SDK فيه `platforms/android-34` و`build-tools/34.0.0`.
الخطوات كاملة في [BUILD.md](BUILD.md)، والسكربت `build-apk.sh` (عدّل مسارات SDK والمشروع في أعلى السكربت أولا).

اختبارات المحرك:

```
javac -encoding UTF-8 -d /tmp/cc core/src/chanedit/*.java core/test/chanedit/*.java
java -Dfile.encoding=UTF-8 -cp /tmp/cc chanedit.TestRunner
```

### تطوير / Credit

Developed by Abo Anas — WhatsApp: [+201555619244](https://wa.me/201555619244)

### الترخيص

الكود وملف التطبيق منشوران هنا؛ جميع الحقوق محفوظة.

---

## English

### What it does

- Opens satellite receiver channel files, edits them, and writes them back with the same file structure: Sunplus Dk `db15` `.bin` files (the layout is detected from the file length), `.sdx` files, `.chl` channel lists, and SQLite channel databases (`program_table`).
- **Arabizes channel names**: an Arabic word dictionary (الرسالة، طيبة، الصعيد، السعيدة، العيلة، وسط البلد…), Arabizi digits read as Arabic letters inside words (3 = ع, 7 = ح, 5 = خ, 2 = ء, 6 = ط, 9 = ص), and ة for final -ah/-eh endings.
- **Kashida** stretching that fills the name up to the 40-character limit, with no trailing tatweel.
- **HD tag**: kept after the Arabized name, in a style you pick from a list: `HD` (default), `[HD]`, `(HD)`, `*HD*`.
- **Sort by category**: Quran & religion, news, sport, kids, movies, series & drama, music, variety, radio (radio always stays last).
- **Your own category order**: in the "sort by category" sheet each category has ▲ ▼ buttons to move it; the order is saved on the phone and used when sorting.
- **Delete test channels**.
- Arabic user interface.

### Install

1. Download the APK from this repository's [Releases](../../releases) page.
2. On the phone: Settings → Apps → Special access (or "Install unknown apps") → allow the browser or file manager you will open the file from.
3. Open the APK and tap Install. Play Protect may warn you because the app is not distributed through Google Play; choose "Install anyway".

### Before writing to your file

- **Back up your channel file before any edit.** The app keeps the file structure intact, but a backup protects you from any mistake.
- Names the dictionary is unsure about stay in English and are listed separately; tick them to Arabize them too.

### Known limits (honestly)

- Tested on the developer's phone only, never in an emulator, and the developer has not seen some screens of the latest build on a real phone display.
- Editing is verified on the Sunplus Dk files that were tested; other chipsets are unconfirmed.
- No fancy styled "HD" glyphs (such as ᴴᴰ): the receiver's font support for them is unverified. The available styles are plain text, in brackets or asterisks.
- The app uses the internet for two things only: the optional update check when it opens, and the "channel files" button that fetches the public file list. It collects no data and needs no account.

### Build from source

No Gradle: plain Java plus `aapt2`, `d8` and `apksigner`.
Requirements: JDK 17, and an Android SDK with `platforms/android-34` and `build-tools/34.0.0`.
See [BUILD.md](BUILD.md); edit the SDK and project paths at the top of `build-apk.sh` first.

### Credit

Developed by Abo Anas — WhatsApp: [+201555619244](https://wa.me/201555619244)

### License

Code and APK are published here; all rights reserved.
