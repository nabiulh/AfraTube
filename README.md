# AfraTube

<p align="center">
  <img src="assets/afratube_icon_512.png" alt="AfraTube Icon" width="128" />
</p>

**AfraTube** হলো একটি হালকা অ্যান্ড্রয়েড লঞ্চার অ্যাপ যা সরাসরি আপনার ফোনের **Titanium Browser** (`io.github.jqssun.helium`)-এর মাধ্যমে `https://m.youtube.com/` লিঙ্কটি **Custom Tab** (অ্যাপের মতো ডার্ক ফুলস্ক্রিন ভিউ) হিসেবে ওপেন করে।

যেহেতু পেজটি সরাসরি Titanium Browser-এর ইঞ্জিনেই চলে, তাই ব্রাউজারে থাকা আপনার **এক্সটেনশন, ইউজারস্ক্রিপ্ট, লগইন ও কুকি** সবই এখানে সরাসরি কাজ করবে।

## Direct Download (APK)
👉 **[Download Latest AfraTube.apk](https://github.com/nabiulh/AfraTube/releases/latest/download/AfraTube.apk)**

## Features
- Opens `https://m.youtube.com/` directly in **Titanium Browser** (`io.github.jqssun.helium`)
- Launches in **Custom Tab** mode (dark toolbar, URL bar hiding, fullscreen app-like feel)
- Automatically falls back to **Full Browser Tab** if Custom Tab is unavailable
- Built-in dark fallback UI if Titanium Browser is not detected
- Persistent release signing & auto-incrementing `versionCode` so future updates install smoothly over the previous version
- Automatically built and released via GitHub Actions
