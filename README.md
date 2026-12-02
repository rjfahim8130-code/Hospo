# Vixo TV (Android)

একটা সাধারণ কিন্তু সুন্দর Android ভিডিও প্লেয়ার অ্যাপ।

## ফিচার

- **Portrait মোড**: প্লেয়ার একদম উপরে থাকবে (YouTube-এর মতো ১৬:৯ আকৃতি)
- **Landscape মোড**: ফুল স্ক্রিন + Immersive (স্ট্যাটাস বার ও ন্যাভিগেশন বার হাইড)
- URL দিয়ে ভিডিও চালানো
- গ্যালারি থেকে ভিডিও সিলেক্ট করা
- Media3 (ExoPlayer) ব্যবহার করা হয়েছে
- ডিফল্ট স্যাম্পল ভিডিও লোড হয়

## কিভাবে ব্যবহার করবেন

### ১. Android Studio দিয়ে

1. প্রজেক্ট ফোল্ডারটি Android Studio-তে Open করুন
2. Gradle Sync হতে দিন
3. Run বাটনে ক্লিক করে অ্যাপে ইনস্টল করুন

### ২. GitHub Actions দিয়ে APK বানানো

1. এই পুরো ফোল্ডারটি একটা GitHub রিপোজিটরিতে পুশ করুন
2. GitHub → Actions ট্যাবে যান
3. **Build APK** workflow রান হবে (অথবা Manual trigger করতে পারেন)
4. শেষ হলে **Artifacts** সেকশন থেকে `app-debug.apk` ডাউনলোড করুন

### কমান্ড লাইন থেকে বিল্ড (লোকাল)

```bash
./gradlew assembleDebug
```

APK পাবেন: `app/build/outputs/apk/debug/app-debug.apk`

## নোট

- প্রথমবার Android Studio খুললে launcher icon-এর জন্য কিছু warning আসতে পারে। File → New → Image Asset দিয়ে নতুন icon বানিয়ে নিতে পারেন।
- Internet permission আছে, তাই অনলাইন ভিডিও চলবে।
- Android 13+ এ গ্যালারি অ্যাক্সেসের জন্য রানটাইম পারমিশন চাইবে।

## টেক স্ট্যাক

- Kotlin
- Media3 (ExoPlayer) 1.11.1
- Material Design Components
- View Binding
- GitHub Actions (CI)
