# নামাজ ও কাজের পরিকল্পনা — পূর্ণাঙ্গ ডকুমেন্টেশন

> এই ডকুমেন্টে প্রজেক্টের প্রতিটি ফাইল, প্রতিটি ফাংশন ও লাইন-ব্লকের কাজ, ডেটার গঠন, অ্যালগরিদম, বিল্ড ও আপডেটের নিয়ম এবং ভবিষ্যতে কী কী করা যায় তা বিস্তারিত লেখা আছে।
> **সতর্কতা (সৎভাবে):** প্ল্যানারের JavaScript অংশ (`index.html`) ব্রাউজারে স্বয়ংক্রিয়ভাবে পরীক্ষা করা হয়েছে। Kotlin/Android অংশ (উইজেট, নোটিফিকেশন, প্রিন্ট ব্রিজ) লেখার সময় কম্পাইল বা ফোনে চালিয়ে দেখা হয়নি; বিল্ডে ত্রুটি এলে লগ দেখে ঠিক করতে হবে। প্রিন্ট/কাগজের মাপ, প্রিন্টারের উল্টানো (duplex) এবং ফোনের ব্যাটারি-সীমাবদ্ধতা বাস্তবে যাচাই করতে হবে।
> পাশের ফাইল `AI_SPEC.md` হলো অন্য কোনো AI/ডেভেলপারকে দিয়ে সমান একটি প্রজেক্ট বানানোর ফিচার-স্পেসিফিকেশন।

## সূচিপত্র
1. প্রজেক্টের পরিচিতি
2. স্থাপত্য (Architecture) ও তথ্যপ্রবাহ
3. প্রজেক্ট স্ট্রাকচার (প্রতিটি ফাইল)
4. ডেটা মডেল (JSON ও SharedPreferences)
5. বিল্ড, সাইনিং, ইনস্টল ও আপডেট
6. Gradle, ওয়ার্কফ্লো ও ম্যানিফেস্ট
7. Kotlin ফাইল: ফাংশন ও লাইন-ব্লক ব্যাখ্যা
8. রিসোর্স ফাইল (লেআউট, ড্রয়েবল, XML)
9. `index.html`: গঠন, CSS, HTML আইডি ও প্রতিটি JavaScript ফাংশন
10. মূল অ্যালগরিদম
11. ফিচার-ভিত্তিক সম্পূর্ণ প্রবাহ
12. সীমাবদ্ধতা, ঝুঁকি ও জানা সমস্যা
13. আরও যা করা যেত (অপশন)
14. কীভাবে নিজে আপডেট করবেন (রেসিপি)
15. পরিশিষ্ট: সূচি (আইডি, কী, Intent, কোড, চ্যানেল)

---

## ১. প্রজেক্টের পরিচিতি
- **নাম:** নামাজ ও কাজ (প্যাকেজ `com.example.prayertimes`).
- **কী করে:** খুলনা (Lat 22.8109787, Lon 89.548567653, UTC+6, ডিফল্ট) অবস্থান অনুযায়ী ৫ ওয়াক্ত নামাজের সময় গণনা করে; কাজের রুটিন/টুডু, মূল কাজ ও ছোট কাজ, ছুটি, প্রক্সি, রিমাইন্ডার, নামাজ ট্র্যাকার, ছোট নোট, খরচ, প্রিন্ট (গ্রাফ, তালিকা, বছরের লম্বা ফিতা), ব্যাকআপ (JSON) এবং দুটি হোম-স্ক্রিন উইজেট দেয়।
- **প্রযুক্তি:** UI ও সব ব্যবসায়িক নিয়ম একটি একক HTML ফাইলে (`index.html`, ভ্যানিলা JS + SVG, কোনো লাইব্রেরি নেই)। Android অ্যাপ হলো `WebView` দিয়ে সেই HTML খোলা একটি খোল। উইজেট, রিমাইন্ডার ও প্রিন্ট Kotlin-এ।
- **ডেটার জায়গা:** WebView-এর `localStorage` (প্রধান সত্য) + Kotlin-এর `SharedPreferences`-এ একটি অনুলিপি (mirror), যা উইজেট ও রিমাইন্ডার পড়ে।
- **ভাষা:** বাংলা UI, বাংলা অঙ্ক (`B()` ও `WidgetRenderer.bn`).

## ২. স্থাপত্য (Architecture) ও তথ্যপ্রবাহ
```
┌──────────────────────────── ফোন ────────────────────────────┐
│  MainActivity (WebView)                                       │
│    index.html  ── localStorage['prayer-planner-v1'] (db)      │
│       │  save() → syncNative() → AndroidBridge.saveData(json) │
│       ▼                                                       │
│  Bridge (JavascriptInterface)                                 │
│       │  Prefs.saveDb(json)  → SharedPreferences "db"         │
│       │  PrayerWidgetProvider.refreshAll()                    │
│       ▼                                                       │
│  Kotlin পাঠক: Planner.today / prayers / holidays              │
│       ├─ WidgetRenderer.render()  → Bitmap সময়রেখা            │
│       ├─ TaskRows.build()         → উইজেটের তালিকা            │
│       └─ Reminders.events()       → নোটিফিকেশন/অ্যালার্ম     │
│                                                               │
│  উইজেট/নোটিফিকেশনের ট্যাপ ── Planner.setStatus/setPray        │
│       │  (১) SharedPreferences-এর db আপডেট                    │
│       │  (২) Prefs.addOp("key","value") — "অপেক্ষমাণ পরিবর্তন" │
│       ▼                                                       │
│  অ্যাপ খুললে/ফিরলে: applyPending() → AndroidBridge.takePending │
│       → localStorage-এর db-তে প্রয়োগ → save()                │
└───────────────────────────────────────────────────────────────┘
```
**মূল নীতি:** একই ডেটা দুই জায়গায় থাকে। JS-এ বদলালে `save()` পুরো `db` Kotlin-এ পাঠায়। Kotlin-এ বদলালে (উইজেট/নোটিফিকেশন) Kotlin নিজের কপি বদলায় এবং একটি "অপেক্ষমাণ তালিকা" (`ops`) বানায়; অ্যাপ জাগলে JS সেটি নিয়ে নিজের ডেটায় বসায়। তাই দুই কপি সময়ের সঙ্গে মিলে যায়।

**আপডেট-চেইন (প্রতি মিনিট):** `PrayerWidgetProvider.schedule()` পরের মিনিটের শুরুতে একটি `AlarmManager` অ্যালার্ম বসায় → `ACTION_REFRESH` → `refreshAll()` → দুই উইজেট আঁকা + `Reminders.cleanup/reschedule` + আবার `schedule()`.

**রিমাইন্ডার-চেইন:** `Reminders.reschedule()` পরবর্তী অপূর্ণ রিমাইন্ডারের সময়ে একটি exact অ্যালার্ম বসায় (`ACTION_FIRE`) → `ReminderReceiver` → `fireDue()` → নোটিফিকেশন দেখায় + পরেরটি বসায়।

## ৩. প্রজেক্ট স্ট্রাকচার (প্রতিটি ফাইল)
| ফাইল | আকার | লাইন |
|---|---|---|
| `.github/workflows/build-apk.yml` | 1,288 বাইট | 38 |
| `BUILD.md` | 14,947 বাইট | 71 |
| `app/build.gradle.kts` | 1,104 বাইট | 36 |
| `app/planner.p12` | 2,406 বাইট |  |
| `app/src/main/AndroidManifest.xml` | 2,965 বাইট | 60 |
| `app/src/main/assets/index.html` | 97,996 বাইট | 284 |
| `app/src/main/java/com/example/prayertimes/MainActivity.kt` | 9,142 বাইট | 196 |
| `app/src/main/java/com/example/prayertimes/Planner.kt` | 10,268 বাইট | 218 |
| `app/src/main/java/com/example/prayertimes/PrayerCalc.kt` | 2,479 বাইট | 55 |
| `app/src/main/java/com/example/prayertimes/PrayerWidgetProvider.kt` | 5,296 বাইট | 98 |
| `app/src/main/java/com/example/prayertimes/Prefs.kt` | 3,805 বাইট | 85 |
| `app/src/main/java/com/example/prayertimes/ReminderReceiver.kt` | 1,399 বাইট | 29 |
| `app/src/main/java/com/example/prayertimes/Reminders.kt` | 15,310 বাইট | 279 |
| `app/src/main/java/com/example/prayertimes/TaskActionActivity.kt` | 1,938 বাইট | 46 |
| `app/src/main/java/com/example/prayertimes/TaskListService.kt` | 5,368 বাইট | 100 |
| `app/src/main/java/com/example/prayertimes/TaskRows.kt` | 1,325 বাইট | 26 |
| `app/src/main/java/com/example/prayertimes/TaskWidgetProvider.kt` | 5,527 বাইট | 95 |
| `app/src/main/java/com/example/prayertimes/WidgetRenderer.kt` | 13,003 বাইট | 243 |
| `app/src/main/res/drawable/add_bg.xml` | 174 বাইট | 4 |
| `app/src/main/res/drawable/ic_check.xml` | 324 বাইট | 5 |
| `app/src/main/res/drawable/ic_check2.xml` | 574 বাইট | 8 |
| `app/src/main/res/drawable/ic_cross_g.xml` | 391 বাইট | 5 |
| `app/src/main/res/drawable/ic_cross_r.xml` | 391 বাইট | 5 |
| `app/src/main/res/drawable/ic_edit.xml` | 446 বাইট | 5 |
| `app/src/main/res/drawable/ic_notif.xml` | 464 বাইট | 5 |
| `app/src/main/res/drawable/ic_tick_r.xml` | 385 বাইট | 5 |
| `app/src/main/res/drawable/widget_bg.xml` | 276 বাইট | 6 |
| `app/src/main/res/layout/pray_choose.xml` | 1,748 বাইট | 24 |
| `app/src/main/res/layout/task_item.xml` | 2,014 বাইট | 35 |
| `app/src/main/res/layout/task_widget.xml` | 6,049 বাইট | 94 |
| `app/src/main/res/layout/widget.xml` | 2,885 বাইট | 52 |
| `app/src/main/res/values/strings.xml` | 338 বাইট | 5 |
| `app/src/main/res/xml/prayer_widget_info.xml` | 445 বাইট | 7 |
| `app/src/main/res/xml/task_widget_info.xml` | 455 বাইট | 7 |
| `build.gradle.kts` | 142 বাইট | 4 |
| `gradle/wrapper/gradle-wrapper.properties` | 200 বাইট | 5 |
| `gradle.properties` | 84 বাইট | 2 |
| `settings.gradle.kts` | 279 বাইট | 7 |

### ফাইলগুলোর ভূমিকা এক নজরে
| ফাইল | ভূমিকা |
|---|---|
| `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/wrapper/gradle-wrapper.properties` | Gradle প্রজেক্টের মূল কনফিগ |
| `app/build.gradle.kts` | অ্যাপ মডিউল: SDK, versionCode, সাইনিং |
| `app/planner.p12` | স্থির সাইনিং কী (আপডেটে ডেটা না হারানোর জন্য) |
| `.github/workflows/build-apk.yml` | GitHub Actions: APK বানায় ও Release-এ দেয় |
| `app/src/main/AndroidManifest.xml` | অনুমতি, Activity, Receiver, Service ঘোষণা |
| `app/src/main/assets/index.html` | পুরো প্ল্যানার (UI + লজিক) |
| `…/MainActivity.kt` | WebView খোল, `AndroidBridge` ব্রিজ |
| `…/Planner.kt` | JSON থেকে কাজ/নামাজ পড়া (JS-এর Kotlin রূপ), স্ট্যাটাস লেখা |
| `…/PrayerCalc.kt` | নামাজের সময় গণনা |
| `…/Prefs.kt` | SharedPreferences ব্যবহার |
| `…/WidgetRenderer.kt` | সময়রেখার বিটম্যাপ আঁকা ও টেক্সট হেল্পার |
| `…/PrayerWidgetProvider.kt` | ছোট উইজেট + মিনিটের টাইমার + `refreshAll` |
| `…/TaskWidgetProvider.kt` | ৫×৩ একত্রিত উইজেট |
| `…/TaskListService.kt` | উইজেটের তালিকা (RemoteViewsService) |
| `…/TaskRows.kt` | তালিকার সারি বানানোর যৌথ হিসাব |
| `…/TaskActionActivity.kt` | উইজেটের ট্যাপ ধরে কাজ করে বন্ধ হওয়া স্বচ্ছ Activity |
| `…/Reminders.kt` | রিমাইন্ডার/অ্যালার্ম/নোটিফিকেশন |
| `…/ReminderReceiver.kt` | অ্যালার্ম ও নোটিফিকেশন-বোতামের Receiver |
| `res/layout/*.xml` | উইজেট ও তালিকা-সারির লেআউট |
| `res/drawable/*.xml` | আইকন ও ব্যাকগ্রাউন্ড |
| `res/xml/*_widget_info.xml` | উইজেটের আকার/বর্ণনা |
| `res/values/strings.xml` | অ্যাপের নাম ও বর্ণনা |
| `BUILD.md` | সংক্ষিপ্ত ব্যবহার-নির্দেশ (ক্রমান্বয়ে বেড়েছে) |

## ৪. ডেটা মডেল

### ৪.১ প্রধান ডেটা: `db` (localStorage কী `prayer-planner-v1`)
এক বড় JSON অবজেক্ট। ডিফল্ট: `{jobs:[],status:{},review:{},colors:{},settings:null}`; বাকি কী (`pray, holidays, rem, notes, expenses, bookmarks, office`) লোডের সময় `??=` দিয়ে তৈরি হয়।

| কী | ধরন | অর্থ |
|---|---|---|
| `jobs` | অ্যারে | কাজের নিয়ম (নিচে ৪.২) |
| `status` | অবজেক্ট | `"<কাজের sid>@<YYYY-MM-DD>"` → `"done"`, `"skip"`, `"off"` (ছুটি, শুধু মূল কাজ), খালি = বাকি |
| `pray` | অবজেক্ট | `"<fajr/dhuhr/asr/maghrib/isha>@<তারিখ>"` → `m` মসজিদে জামাত, `g` কয়েকজনে জামাত, `s` একাকি, `q` কাজা, `x` পড়া হয়নি |
| `holidays` | অ্যারে | `{id, from, to, label, scope}`; `scope` = `"all"` (সব মূল কাজ) বা কোনো মূল কাজের `id` |
| `rem` | অবজেক্ট | রিমাইন্ডারের সেটিং: `{on, lead(0/5/10/15/30), style('n'/'a'), snooze(5/10/15/30), pray, prayEnd}` |
| `settings` | অবজেক্ট | `{lat, lon, tz, method}` (স্ট্রিং) |
| `colors` | অবজেক্ট | `"cat:<ক্যাটাগরি>"` → রং |
| `bookmarks` | অ্যারে | তারিখের স্ট্রিং |
| `review` | অবজেক্ট | পুরনো সাপ্তাহিক পর্যালোচনার লেখা (এখন UI নেই, ব্যাকআপে আসে) |
| `notes` | অ্যারে | নৈমিত্তিক কাজ: `{id,text,mins (প্রতিবার),times (পিরিয়ডে কতবার),period ('once'/'day'/'week'/'month'/'days'),every (days-এর দৈর্ঘ্য),start,repeat,until}` |
| `noteLog` | অ্যারে | নোটের অগ্রগতি/সমাপ্তি: `{n: নোট id, p: পিরিয়ড-শুরুর তারিখ, t:'part'/'done', m: মিনিট, at: ISO-সময়}`; `done`-এর `at` থেকেই গ্রাফে ◆ চিহ্ন |
| `expenses` | অ্যারে | `{id,day,type,text,cat,amount}`; `type`: `in` আয়, `out` খরচ, `lb` ঋণ নিলাম, `lg` ঋণ দিলাম, `rb` ঋণ পরিশোধ করলাম, `rg` ঋণের টাকা ফেরত পেলাম; ঋণের ধরনে `cat` = ব্যক্তির নাম; `type` না থাকলে খরচ |
| `lessons` | অ্যারে | ক্লাস কার্ড: `{id,job,title,cls,unit,lesson,session,outcomes[],materials,steps[{n,m,lines[{t,d}],refs[{f,p,n}]}],after,board[]}` |
| `lessonLast` | অবজেক্ট | কাজের id → সর্বশেষ খোলা কার্ডের id (উইজেট থেকে সরাসরি খুলতে) |
| `ann` | অবজেক্ট | পিডিএফ-পৃষ্ঠার মার্ক: `"<ফাইল>|<পিডিএফ-সূচক>"` → স্ট্রোক `{k:'p'/'h',c,w,p:[x,y,…]}` (স্থানাঙ্ক চওড়ার অনুপাতে) |
| `pdfOff` | অবজেক্ট | `ফাইল` → ছাপা পৃষ্ঠা-নম্বর ও পিডিএফ-ক্রমের সমন্বয় (পিডিএফ-সূচক = ছাপা + সমন্বয় − ১) |
| `expCats` | অ্যারে | খরচের খাতের তালিকা (ডিফল্ট ৮টি; যোগ/মোছা যায়) |
| `incCats` | অ্যারে | আয়ের খাতের তালিকা (ডিফল্ট: বেতন, টিউশন, উপহার, অন্যান্য আয়) |
| `office` | অবজেক্ট/null | পুরনো মাদ্রাসা-সেটিং; `migrateOffice()` এটিকে মূল কাজে রূপান্তর করে `null` করে |

### ৪.২ কাজ (`jobs[i]`)
| ক্ষেত্র | অর্থ |
|---|---|
| `id` | অনন্য আইডি (`Date.now().toString(36)+random`) |
| `title`, `short`, `cat`, `color` | নাম, ছোট নাম (গ্রাফে), ক্যাটাগরি, রং |
| `repeat` | `once` / `daily` / `weekly` / `monthly` / `dates` |
| `start`, `until` | শুরু ও শেষ তারিখ; `until` খালি = শেষ নেই (চলমান) |
| `week` | `[0..6]` (রবি=0 … শনি=6) — `weekly`-র বার |
| `month` | `[1..31]` — `monthly`-র তারিখ |
| `dates` | `["YYYY-MM-DD"]` — `dates`-এর নির্দিষ্ট তারিখ |
| `at`, `end` | শুরু ও (ঐচ্ছিক) শেষ সময় `"HH:MM"` |
| `slots` | ঐচ্ছিক। `[{at,end,days[]}]`; একই কাজের একাধিক সময়। `days` খালি = সব বার। `slots[0]` সবসময় প্রথম সময় (`at/end`-এর প্রতিরূপ)। শুধু `weekly/daily`-তে `days` প্রযোজ্য |
| `parent` | `true` = মূল কাজ (উপস্থিত/অনুপস্থিত/ছুটি) |
| `pid` | ছোট কাজ হলে মূল কাজের `id` |
| `rem` | `''` (ডিফল্ট) / `'off'` / `'n'` / `'a'` |
| `proxy` | `{of: কাজের id, date: বাদ পড়া তারিখ}` — প্রক্সি কাজ |
| `tags` | `{ "YYYY-MM-DD": "লেখা" }` — দিনভিত্তিক ট্যাগ (রুম নম্বর ইত্যাদি) |
| `cls` | পুরনো "ক্লাস" ফ্ল্যাগ (এখন `pid` দিয়ে বদলানো) |

**স্ট্যাটাস-কী নিয়ম:** `sid = id` (প্রথম সময়) অথবা `id~N` (N-তম অতিরিক্ত সময়, N≥1). কী = `sid + '@' + তারিখ`. JS-এ `slotsOn()` সময়ভিত্তিক "ভিউ" বানায় যার `sk` ক্ষেত্র আছে; `key(j,s) = (j.sk||j.id)+'@'+s`.

### ৪.৩ ব্যাকআপ ফাইলের গঠন (JSON রপ্তানি)
```json
{ "app":"prayer-planner", "version":1, "exportedAt":"ISO", "data": { …পুরো db… } }
```
**আমদানির নিয়ম (`impfile.onchange`):** ফাইলটি ≤৫ MB; `data.jobs` অ্যারে থাকতে হবে; প্রতিটি কাজ `cleanJob()`-এ যাচাই; একই `id` থাকলে ব্যাকআপের সংস্করণ বসে (বাকিগুলো ফোনে থাকে — **মুছে না**); `status` (`done/skip/off`), `pray`, `holidays`, `rem`, `notes`, `expenses`, `bookmarks`, `review`, `colors`, `office` যাচাই করে মেশে। `__proto__/constructor/prototype` কী বাদ দেওয়া হয়।

### ৪.৪ Kotlin-এর SharedPreferences (`prayer_prefs`)
| কী | ধরন | ব্যবহার |
|---|---|---|
| `db` | String | পুরো `db`-এর JSON অনুলিপি |
| `lat`,`lon`,`tz`,`method` | String | অবস্থান ও গণনা-পদ্ধতি (db.settings থেকে) |
| `ops` | String(JSON অ্যারে) | অপেক্ষমাণ পরিবর্তন: `[{k,v}]` — `k` = `sid@তারিখ` অথবা `p:<ওয়াক্ত>@তারিখ` |
| `shift`,`shiftAt` | Int, Long | ছোট/একত্রিত উইজেটের সময়রেখা সরানো (±১২ ঘণ্টা); ৫ মিনিট পর ০ |
| `open`,`openAt` | String, Long | কোন নামাজের সারি ৫-আইকন মোডে খোলা (৯০ সেকেন্ড) |
| `fired` | String(JSON অ্যারে) | পাঠানো রিমাইন্ডারের চাবি (ডুপ্লিকেট ঠেকাতে) |
| `listPos`,`listAt` | Int, Long | উইজেটের তালিকার স্ক্রল-অবস্থান (২ মিনিট) |

### ৪.৫ অপেক্ষমাণ-পরিবর্তন প্রোটোকল (`ops`)
1. উইজেট/নোটিফিকেশন → `Planner.setStatus(ctx,id,date,v)` বা `setPray(...)`.
2. সেটি `SharedPreferences`-এর `db` JSON-এ `status`/`pray` বদলায় এবং `Prefs.addOp(key,value)` করে।
3. অ্যাপ খুললে/ফিরলে `applyPending()` → `AndroidBridge.takePending()` (পড়লে মুছে যায়) → JS-এ `db.status[...]` / `db.pray[...]` বসায় → `save()`.
4. নৈমিত্তিক কাজের সমাপ্তি: কী `n:<নোট id>|<পিরিয়ড-শুরু>|<ISO-সময়>`, মান `done` (রেগুলার এক্সপ্রেশন `^n:[A-Za-z0-9_-]{1,40}\|\d{4}-\d\d-\d\d\|…Z$`); JS `noteLog`-এ একই `n,p,t,at` না থাকলে যোগ করে।
5. রেগুলার এক্সপ্রেশন: কাজ `^[^@:]+@\d{4}-\d\d-\d\d$` (মান `done/skip/''`); নামাজ `^p:(fajr|dhuhr|asr|maghrib|isha)@\d{4}-\d\d-\d\d$` (মান `m/g/s/q/x/''`).

## ৫. বিল্ড, সাইনিং, ইনস্টল ও আপডেট
- **GitHub Actions:** `Actions → Build APK → Run workflow`. কাজ: checkout → প্রজেক্ট-ফোল্ডার খোঁজা (`settings.gradle.kts` যেখানে) → JDK 17 → Android SDK (`platform-tools`) → Gradle 8.2 → `gradle assembleDebug` → `app-debug.apk` কে `planner.apk` নামে কপি → আর্টিফ্যাক্ট `planner-apk` → Release (`build-<run_number>`) তৈরি।
- **আপডেটে ডেটা থাকে কেন:** প্রতিবার একই `planner.p12` কী দিয়ে সই হয় এবং `versionCode` (`100 + GITHUB_RUN_NUMBER`) বাড়ে। কী বদলালে বা হারালে Android আপডেট নেয় না → আনইনস্টল লাগবে (ডেটা যাবে; আগে JSON ব্যাকআপ নিন)।
- **সাইনিং-কীর সতর্কতা:** পাসওয়ার্ড `planner123` সোর্সে লেখা। রিপোজিটরি **Private** রাখুন। Play Store-এ দিতে চাইলে নতুন কী ও Secrets ব্যবহার করুন।
- **প্রথমবার/কী বদলের পর:** পুরনো অ্যাপ থেকে ব্যাকআপ → আনইনস্টল → নতুন APK ইনস্টল → ব্যাকআপ লোড।
- **অনুমতি:** অ্যান্ড্রয়েড ১৩+-এ `POST_NOTIFICATIONS` চাওয়া হয় (`MainActivity.onCreate`)। ব্যাটারি-সীমা বন্ধ করা (MIUI-তে Autostart চালু) রিমাইন্ডার ও মিনিট-হালনাগাদের জন্য জরুরি।

## ৬. Gradle, ওয়ার্কফ্লো ও ম্যানিফেস্ট

### `settings.gradle.kts`
- রিপোজিটরি: Google, Maven Central, Gradle Plugin Portal; `FAIL_ON_PROJECT_REPOS` (মডিউলে আলাদা রিপো নিষিদ্ধ)।
- `rootProject.name="PlannerApp"`, মডিউল `:app`.

### `build.gradle.kts` (রুট)
- AGP `8.2.2`, Kotlin Android প্লাগইন `1.9.22` (`apply false`).

### `gradle.properties`
- `org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8` — মেমরি ও এনকোডিং (বাংলা অক্ষরের জন্য UTF-8)।
- `android.nonTransitiveRClass=true` — প্রতি মডিউলের নিজস্ব R।

### `gradle/wrapper/gradle-wrapper.properties`
- Gradle 8.2 ডিস্ট্রিবিউশনের ঠিকানা (ওয়ার্কফ্লো নিজে `gradle-version: 8.2` ইনস্টল করে, wrapper জার না থাকলেও চলে)।

### `app/build.gradle.kts`
| লাইন-ব্লক | কাজ |
|---|---|
| `plugins{…}` | Android অ্যাপ + Kotlin |
| `namespace`, `applicationId` | `com.example.prayertimes` (বদলালে ডেটা/সাইন আলাদা অ্যাপ হবে) |
| `compileSdk=34`, `targetSdk=34`, `minSdk=24` | Android ৭.০+ |
| `versionCode`, `versionName` | `GITHUB_RUN_NUMBER` থেকে (লোকালে ১/`3.0`) |
| `signingConfigs.fixed` | `planner.p12`, পাসওয়ার্ড/অ্যালিয়াস, `storeType=pkcs12` |
| `buildTypes` | debug ও release দুটোই `fixed` দিয়ে সই; release-এ minify বন্ধ |
| `compileOptions`/`kotlinOptions` | Java/JVM 17 |

### `.github/workflows/build-apk.yml`
| ধাপ | কাজ |
|---|---|
| `on: workflow_dispatch` | হাতে চালানো |
| `permissions: contents: write` | Release বানাতে |
| Find project folder | `settings.gradle.kts`-এর ফোল্ডার `PROJECT_DIR` |
| setup-java 17 (temurin), setup-android (`platform-tools`), setup-gradle 8.2 | টুলচেইন |
| Build debug APK | `gradle assembleDebug --stacktrace` |
| Name the APK | `planner.apk` |
| upload-artifact `planner-apk` | ডাউনলোডযোগ্য জিপ |
| action-gh-release | `build-N` ট্যাগে সরাসরি APK |

### `AndroidManifest.xml`
| উপাদান | কাজ |
|---|---|
| `WRITE_EXTERNAL_STORAGE(≤28)` | পুরনো ফোনে Downloads-এ ফাইল লেখা |
| `SCHEDULE_EXACT_ALARM(≤32)`, `USE_EXACT_ALARM` | সঠিক সময়ের অ্যালার্ম |
| `POST_NOTIFICATIONS` | ১৩+-এ নোটিফিকেশন |
| `USE_FULL_SCREEN_INTENT` | অ্যালার্ম-ধরনের পূর্ণ-পর্দা নোটিফিকেশন |
| `VIBRATE`, `RECEIVE_BOOT_COMPLETED` | ভাইব্রেশন; রিবুটের পর টাইমার |
| `application` | `allowBackup=true`, থিম Material Light NoActionBar, আইকন সিস্টেম-ডিফল্ট |
| `MainActivity` | `exported`, `singleTop`, `configChanges` (ঘোরালে WebView রিস্টার্ট হয় না) |
| `PrayerWidgetProvider` receiver | উইজেট আপডেট + BOOT/PACKAGE_REPLACED/TIME_SET/TIMEZONE ইভেন্ট |
| `TaskWidgetProvider` receiver | একত্রিত উইজেট |
| `TaskActionActivity` | `exported=false`, স্বচ্ছ থিম, `noHistory`, `excludeFromRecents`, `taskAffinity=""` |
| `ReminderReceiver` | `exported=false` (শুধু নিজস্ব PendingIntent) |
| `TaskListService` | `BIND_REMOTEVIEWS` অনুমতি সহ |

## ৭. Kotlin ফাইল: ফাংশন ও লাইন-ব্লক ব্যাখ্যা
> লাইন-নম্বর বর্তমান সংস্করণের। কোড বদলালে নম্বর সরে যেতে পারে; নাম দিয়ে খুঁজুন।

### ৭.১ `MainActivity.kt` (১৯৬ লাইন)
`WebView` দিয়ে `assets/index.html` খোলে এবং JS ↔ Kotlin ব্রিজ দেয়।

| লাইন | কাজ |
|---|---|
| 1–30 | প্যাকেজ ও ইমপোর্ট (WebView, Print, Settings, MediaStore, JSON) |
| 31–33 | `class MainActivity : Activity()`; `web` = WebView; `fileCb` = ফাইল-বাছাইয়ের কলব্যাক |
| 36–42 | `onCreate`: WebView তৈরি, `setContentView`, JavaScript ও DOM-storage চালু (localStorage-এর জন্য জরুরি), সাধারণ `WebViewClient` |
| 44–62 | `WebChromeClient.onShowFileChooser`: HTML-এর `<input type=file>` চাপলে সিস্টেমের ফাইল-পিকার (`ACTION_GET_CONTENT`, `*/*`) খোলে। এটি না থাকলে ব্যাকআপ লোড হয় না |
| 63 | `addJavascriptInterface(Bridge(...), "AndroidBridge")` — JS-এ `window.AndroidBridge` |
| 64 | `load(intent)`: URL বানিয়ে HTML খোলা |
| 65 | `Reminders.ensureChannels(this)` নোটিফিকেশন-চ্যানেল নিশ্চিত |
| 66–68 | অ্যান্ড্রয়েড ১৩+-এ `POST_NOTIFICATIONS` অনুমতি চাওয়া |
| 69 | `PrayerWidgetProvider.refreshAll(this)` উইজেট ও রিমাইন্ডার সতেজ করা |
| 73–82 | `onActivityResult`: ফাইল-পিকারের ফল `fileCb`-তে ফেরত; অন্যটি `super`-এ |
| 84–88 | `onNewIntent`: Activity চালু থাকা অবস্থায় নতুন Intent (উইজেট/নোটিফিকেশন থেকে) এলে URL আবার লোড |
| 90–97 | `load(i)`: Intent-extras → URL প্যারামিটার: `mode` (ডিফল্ট `week`), `add=1`, `edit=<id>`, `date=<তারিখ>`, `pray=<ওয়াক্ত@তারিখ>`; ফলাফল `file:///android_asset/index.html?app=1&mode=…` |
| 100–102 | `onBackPressed`: WebView-এ পিছনে যাওয়া সম্ভব হলে যায়, নইলে বের হয় |
| 104–105 | অনুরোধ-কোড `REQ_FILE=4711`, `REQ_NOTIF=4712` |
| 107–110 | `class Bridge(ctx, act, web)` ও `toast()` (UI থ্রেডে Toast) |
| 113–125 | `saveData(json)`: ১) `Prefs.saveDb(json)` ২) JSON-এর `settings` থাকলে lat/lon/tz/method `Prefs.save` ৩) `refreshAll` |
| 128–143 | `openNotifSettings()` (অ্যাপের নোটিফিকেশন-সেটিংস), `openBatterySettings()` (ব্যাটারি-অপ্টিমাইজেশন তালিকা) |
| 146–162 | `printPage(paper, margin)`: UI থ্রেডে `PrintManager.print(...)`; `paper` "A3…" হলে A3 নইলে A4; "landscape" থাকলে আড়াআড়ি; `margin` হলে ১০ মিমি (394 মিল) নইলে শূন্য; সিস্টেম প্রিন্ট ডায়ালগে "PDF হিসেবে সংরক্ষণ" মেলে |
| 164–165 | `testNotification()` → `Reminders.test` |
| 168–169 | `takePending()` → `Prefs.takeOps` (অপেক্ষমাণ পরিবর্তন JSON, পড়লে মুছে যায়) |
| 172–194 | `saveFile(name, mime, base64)`: Android 10+ হলে `MediaStore.Downloads`-এ, নইলে সরাসরি Downloads ডিরেক্টরিতে লেখা; Toast দেখায় |

### ৭.২ `Prefs.kt` (৮৫ লাইন)
`object Prefs` — SharedPreferences `prayer_prefs`-এর পাতলা মোড়ক।
| ফাংশন | লাইন | কাজ |
|---|---|---|
| `data class Cfg(lat,lon,tz,method)` | 8 | অবস্থান-কনফিগ |
| `sp(c)` | 10 | SharedPreferences হ্যান্ডেল |
| `load(c)` | 12–20 | সংরক্ষিত মান; না থাকলে ডিফল্ট খুলনা (22.8109787, 89.548567653, UTC+6, Karachi) |
| `save(...)` | 22–25 | চারটি স্ট্রিং লেখা |
| `saveDb(c,json)` | 27 | `db` অনুলিপি লেখা |
| `addOp(c,k,v)` | 30–34 | `ops` JSON অ্যারেতে `{k,v}` যোগ |
| `takeOps(c)` | 36–40 | অ্যারে ফেরত দিয়ে মুছে দেয় |
| `shift/setShift` | 43–50 | সময়রেখার সরানো; ৫ মিনিট পর ০; `-12..12`-এ বাঁধা |
| `prayOpen/setPrayOpen` | 53–60 | উইজেটে খোলা নামাজ-সারি (৯০ সেকেন্ড) |
| `fired/setFired` | 63–72 | পাঠানো রিমাইন্ডারের চাবির সেট |
| `listPos/setListPos` | 75–82 | তালিকার স্ক্রল-অবস্থান (২ মিনিট) |
| `db(c)` | 84 | `db` JSON পড়া (null হতে পারে) |

### ৭.৩ `PrayerCalc.kt` (৫৫ লাইন)
নামাজের সময় গণনা — JS-এর `prayer(s)`-এর সমতুল্য; ফল দশমিক ঘণ্টা (স্থানীয় সময়)।
| লাইন | কাজ |
|---|---|
| 7–10 | `METHODS`: নাম → (ফজরের কোণ, ইশার কোণ বা -1)। MWL (18,17), Karachi (18,18), ISNA (15,15), Egypt (19.5,17.5), Makkah (18.5, ইশা = সূর্যাস্ত+১.৫ ঘণ্টা) |
| 12–17 | `fix(a,n)` মান `[0,n)`-এ আনা; `rad`, `deg` রূপান্তর |
| 19–25 | `julian(y,m,d)` জুলিয়ান দিন সংখ্যা |
| 27–35 | `sunPos(jd)`: সূর্যের গড় ও প্রকৃত দ্রাঘিমা, বক্রতা (obliquity), ডিক্লিনেশন ও সমীকরণ-সময় (equation of time) |
| 37 | `compute(lat,lng,tz,method,y,m,d)` প্রবেশ-বিন্দু; ফল `Map<String,Double?>` |
| 39–40 | `decl, eqt` ও সূর্য-মধ্যাহ্ন `mid = 12 - eqt` |
| 41–44 | `at(angle)`: ঘণ্টা-কোণ; মান `[-1,1]`-এর বাইরে হলে `NaN` (মেরু অঞ্চলে সময় নেই) |
| 45 | `asrAngle(f)`: আসরের ছায়া-গুণক (f=1 শাফিঈ, f=2 হানাফী) থেকে সূর্যের উচ্চতা-কোণ |
| 46 | `adj = tz - lng/15` স্থানীয় সময়ে সংশোধন |
| 47–52 | `fajr, sunrise(0.833°), dhuhr(mid+1 মিনিট), asr, asrH, maghrib(সূর্যাস্ত), isha` |
| 53 | সীমাবদ্ধ নয় এমন মান `fix(v+adj,24)`; নইলে `null` |

### ৭.৪ `Planner.kt` (২১৮ লাইন)
JSON থেকে কাজ ও নামাজ পড়ে — JS-এর `occurs/jobs/waqt`-এর Kotlin রূপ।
| লাইন | কাজ |
|---|---|
| 12–18 | `Job`: id, title, start, until, at, end, color(Int), repeat, week, month, dates, tags, parent, pid, rem, slots |
| 21 | `Slot(at,end,days)` |
| 23–34 | `Item(job,date,status, at,end,sid)`: একটি দিনের একটি ঘটনা (সময়-ভাগ হলে `at/end/sid` আলাদা); `label` = শিরোনাম + ট্যাগ; `startH/endH` = দশমিক ঘণ্টা |
| 37–40 | `Pray(key,name,date,status,a,b,color)`: ওয়াক্তের শুরু `a` ও শেষ `b` |
| 42–48 | `shiftDate(d,delta)` তারিখ যোগ-বিয়োগ (UTC ক্যালেন্ডারে) |
| 51–72 | `prayers(ctx,date)`: আজ ও পরের দিনের সময় গণনা; স্ট্যাটাস `db.pray`-এ; ফজর→সূর্যোদয়, যোহর→আসর(হানাফী), আসর(হানাফী)→মাগরিব, মাগরিব→ইশা, ইশা→পরের ফজর (সর্বোচ্চ ২৪:০০) |
| 74–77 | `hours("HH:MM")` → দশমিক |
| 79–89 | `ints/strs` JSONArray → Set |
| 91–98 | `parseSlots` |
| 100–112 | `expand(job,date,status)`: `slots` না থাকলে ১টি; থাকলে প্রতি সময়ের জন্য ১টি (সাপ্তাহিক/দৈনিকে `days`-এ আজকের বার না থাকলে বাদ); `sid = id` বা `id~i` |
| 114–141 | `load(ctx)`: `db` JSON → `(জবের তালিকা, status অবজেক্ট)`; ত্রুটিতে খালি |
| 143–148 | `dow(d)` রবি=0 (JS-এর `getUTCDay`-এর মতো) |
| 150–161 | `occurs(job,d)`: `dates` → তালিকায়; `start` খালি/আগে হলে না; `until` পরে হলে না; `daily`/`once`/`weekly`/`monthly` |
| 163–175 | `Hol` ও `holidays(ctx)` পার্সার |
| 178–189 | `today(ctx,date)`: ১) জব+স্ট্যাটাস ২) ছুটি-চেক (`off(j)`: শুধু মূল কাজ/ছোট কাজের জন্য; নিজের স্ট্যাটাস `off` বা ছুটির তালিকায় পড়লে, অথবা মূল কাজ ছুটিতে হলে বাদ) ৩) `occurs` ৪) `expand` ৫) সময়ে সাজানো |
| 192–203 | `setStatus`: SharedPreferences-এর `db`-তে `status["id@date"]` লেখে + `addOp` |
| 206–217 | `setPray`: `pray["key@date"]` লেখে + `addOp("p:key@date")` |

### ৭.৫ `WidgetRenderer.kt` (২৪৩ লাইন)
টেক্সট-হেল্পার ও সময়রেখার বিটম্যাপ।
| লাইন | কাজ |
|---|---|
| 10 | `DANGER` = "এখন"-এর লাল রং |
| 12–13 | `MONTHS` বাংলা মাসের নাম |
| 15 | `Ev(key,name,color,t)` নামাজের ঘটনা |
| 17–22 | `META` ৭টি সময়ের কী-নাম-রং (ফজর, সূর্যোদয়, যোহর, আসর শাফিঈ/হানাফী, মাগরিব, ইশা) |
| 24–28 | `SKY` দিনের রং-গ্র্যাডিয়েন্টের (ঘণ্টা, রং) জোড়া |
| 30–33 | `Snap(iso,d,m,now,evs,nextName,left)` "এখনকার ছবি" |
| 35 | `bn()` ইংরেজি অঙ্ক → বাংলা |
| 37–42 | `weekday(iso)` বাংলা বারের নাম |
| 44–49 | `hhmm`, 51–56 `durShort` ("২ ঘ ৮ মি") |
| 58–62 | `paint(...)` Paint তৈরি |
| 64–80 | `snap(ctx)`: tz অনুযায়ী এখন; আজ-কালকের সময়; আজকের পরের ঘটনা (`up`); না থাকলে কালকের ফজর পর্যন্ত বাকি |
| 82–83 | ডিফল্ট প্রস্থ `TW=560`, উচ্চতা `TH=166` |
| 86–93 | `h12(h, ap)` ১২ ঘণ্টার "h:mm" (AM/PM ঐচ্ছিক) |
| 99–120 | `render(ctx, bw, ratio)`: কেন্দ্র = এখন + `shift`; উইন্ডো = কেন্দ্র±১২ ঘণ্টা; `ratio>0` হলে উচ্চতার গুণক `vf` (১–২.৬) ও `barTop/barBottom/th` গণনা; Bitmap ও Canvas |
| 122–139 | আকাশের রং: প্রতি দিনের জন্য `SKY` জোড়া ধরে ছোট গ্র্যাডিয়েন্ট-টুকরো, উইন্ডোর সঙ্গে ক্লিপ; উপরে সাদা আবরণ |
| 140–155 | তারিখ-ধরে নামাজ (`PrayerCalc`) ও কাজ (`Planner.today`) সংগ্রহ; কাজের সময় `d*24 + ঘণ্টা` |
| 156–173 | মধ্যরাতের দাগ ও তারিখ-লেবেল (বাঁ প্রান্তে আজকের তারিখ যদি কাছে মধ্যরাত না থাকে) |
| 174–179 | সময়রেখার ব্যান্ড (আধা-স্বচ্ছ সাদা + কালো ফ্রেম) |
| 180–202 | কাজের বার: শুরু অনুযায়ী সাজিয়ে সর্বোচ্চ ৩ সারিতে বসানো (`laneEnd`); স্ট্যাটাস থাকলে ঝাপসা; প্রস্থ ≥৫৬px হলে ভেতরে নাম (ellipsize) |
| 203–213 | নামাজের রেখা ও লেবেল (৪ স্তরে ঘূর্ণি; কিনারায় আটকে রাখা) |
| 214–226 | ঘণ্টার দাগ (প্রতি ঘণ্টা), প্রতি ৩ ঘণ্টায় "৬ AM" লেবেল |
| 227–243 | "এখন": লাল রেখা, তীর, "এখন h:mm AM" বক্স (উইন্ডোর বাইরে গেলে আঁকে না) |

### ৭.৬ `PrayerWidgetProvider.kt` (৯৮ লাইন) — ছোট উইজেট + টাইমার
| লাইন | কাজ |
|---|---|
| 16–19 | `onUpdate`: প্রতিটি উইজেট আঁকা + `schedule` |
| 21 | `onEnabled`: প্রথম উইজেট বসালে টাইমার |
| 23–34 | `onReceive`: `ACTION_SHIFT` (‹ এখন › বোতাম: `delta` যোগ বা `reset`), `ACTION_REFRESH`/BOOT/PACKAGE_REPLACED/TIME_SET/TIMEZONE_CHANGED → `refreshAll` |
| 37–38 | অ্যাকশন-ধ্রুবক |
| 40–43 | `refreshIntent`: `ACTION_REFRESH` ব্রডকাস্ট, request-code 0 |
| 46–59 | `schedule`: পরের মিনিটের শুরুর সময় (`(now/60000+1)*60000`); API31+ এ exact অনুমতি না থাকলে `setAndAllowWhileIdle`, নইলে `setExactAndAllowWhileIdle`; `SecurityException`-এও ফলব্যাক |
| 62–74 | `refreshAll`: দুই উইজেটের আইডি; আঁকা; `Reminders.cleanup/reschedule`; উইজেট না থাকলে টাইমার বাতিল, নইলে পরেরটি বসানো |
| 76–80 | `shiftPi`: ‹ এখন › বোতামের PendingIntent |
| 82–96 | `update`: তারিখ, "পরবর্তী:" লেখা, বিটম্যাপ, ক্লিক-ইন্টেন্ট (ছবি → অ্যাপ সপ্তাহ-মোড; বোতাম request-code `4000+id*3+{0,1,2}`) |

### ৭.৭ `TaskWidgetProvider.kt` (৯৫ লাইন) — ৫×৩ একত্রিত উইজেট
| লাইন | কাজ |
|---|---|
| 16–19, 21–25 | `onUpdate`, `onAppWidgetOptionsChanged` (রিসাইজে পুনরায় আঁকা), `onEnabled` |
| 27–39 | `onReceive`: `ACTION_SCROLL` → তালিকার সারি সংখ্যা `n`; নতুন অবস্থান = বর্তমান + `delta`, `0..n-1`-এ বাঁধা; `Prefs.setListPos`; `partiallyUpdateAppWidget` দিয়ে শুধু `setScrollPosition` |
| 44–47 | `scrollPi` |
| 49–93 | `update`: তারিখ (`tw_day`) ও বার (`tw_wd`); পরবর্তী নামাজ ও পরবর্তী কাজ; উইজেটের `OPTION_APPWIDGET_MIN_WIDTH/HEIGHT` থেকে গ্রাফের অনুপাত (`graphH=(hDp-58)*0.64`) → `render(ctx,420,ratio)`; তালিকার `setRemoteAdapter` ও `setEmptyView`; ক্লিক-টেমপ্লেট (`TaskActionActivity`, mutable); বোতাম-ক্লিক (গ্রাফ→অ্যাপ, ＋→নতুন কাজ, ‹ এখন ›, ঘড়ি→রিসেট, ▲▼→স্ক্রল) |

### ৭.৮ `TaskRows.kt` (২৬ লাইন)
`build(ctx)`: আজকের `Planner.today` → বাকি (স্ট্যাটাস খালি) কাজ; ছোট কাজ কেবল মূল কাজ `done` হলে (বা মূল কাজ না থাকলে) আসে; ওয়াক্ত শুরু হয়ে গেছে ও চিহ্নহীন হলে নামাজের সারি; ফজরের আগে হলে গতকালের চিহ্নহীন ইশা (`t=-1` → সবার ওপরে); সময় অনুযায়ী সাজানো। `Row(task, pray, t, parentTitle)`.

### ৭.৯ `TaskListService.kt` (১০০ লাইন)
`RemoteViewsService` + `Factory`। `onDataSetChanged` → `TaskRows.build`। `getViewAt`: ১) নামাজ-সারি খোলা থাকলে `pray_choose` লেআউট (৫ আইকন) ২) নইলে `task_item`: নামাজে ◉, ✓✓ দ্রুত, ✎/নামে চাপলে খোলা ৩) কাজে ●/■, ✓ (done), মূল/ছোট কাজে ✗ (skip) দৃশ্যমান, বাকিতে অদৃশ্য। `fill(op)` = ক্লিক-ফিল-ইন Intent (`op,id,date[,v]`); `getViewTypeCount()=2`।

### ৭.১০ `TaskActionActivity.kt` (৪৬ লাইন)
স্বচ্ছ Activity। `op` অনুযায়ী: `done/skip` → `Planner.setStatus`; `pray_m` → `setPray(m)`; `pray_set` → বৈধ মান হলে `setPray` ও খোলা সারি বন্ধ; `pray_open/pray_close` → `Prefs.setPrayOpen`; `edit` → `MainActivity` (mode=day, edit=id, date). শেষে `finish()` (ব্যবহারকারী কোনো পর্দা দেখে না)। প্রতিটি পরিবর্তনের পর `refreshAll`.

### ৭.১১ `Reminders.kt` (২৭৯ লাইন)
| লাইন | কাজ |
|---|---|
| 22–27 | অ্যাকশন (`REMIND_FIRE`, `REMIND_DO`, `REMIND_SNOOZE_FIRE`) ও চ্যানেল-আইডি (`tasks_n`, `tasks_a`, `prayer`) |
| 29–36 | `Ev(kind,id,date,whenMs,title,text,color,style,role)`; `key = kind|id|date|whenMs`; `nid = hash(kind|id|date) & 0x7FFFFF` |
| 37–46 | `Cfg` ও `settings(ctx)`: `db.rem` (না থাকলে ডিফল্ট চালু) |
| 48–53 | `epoch(date,h,tz)`: স্থানীয় সময় → UTC মিলিসেকেন্ড |
| 56–92 | `events(ctx)`: আজ থেকে ২ দিন; কাজ (চিহ্নহীন, `rem!='off'`, ছোট কাজ কেবল মূল কাজ done হলে); সময় = শুরু − `lead` মিনিট; শৈলী = কাজের `rem` নইলে সাধারণ সেটিং; নামাজ শুরু (`p`) ও শেষের ৩০ মিনিট আগে (`pe`, যদি ওয়াক্ত ≥১.৫ ঘণ্টা) |
| 94–97 | `firePi`: request-code 77 |
| 99–110 | `setExact`: API31+ এ অনুমতি না থাকলে `setAndAllowWhileIdle`, নইলে exact; `RTC_WAKEUP` |
| 113–122 | `reschedule`: এখনই-দেয় কিছু থাকলে ১.৫ সেকেন্ড পরে; নইলে সবচেয়ে কাছের ভবিষ্যৎ ঘটনায়; কিছু না থাকলে বাতিল |
| 125–133 | `fireDue`: সময়-পাওয়া (−১৫ মিনিট…+২০ সেকেন্ড) ও অপাঠানো ঘটনা `show`; ২ দিনের পুরনো চাবি ছাঁটা; `reschedule` |
| 135–157 | `ensureChannels` (API26+): তিন চ্যানেল (HIGH, লাইট, ভাইব্রেশন; অ্যালার্ম চ্যানেলে `USAGE_ALARM` + অ্যালার্ম রিংটোন) |
| 160–170 | `isDone`: `id=="test"` হলে `false`; কাজে মুছে গেলে বা স্ট্যাটাস থাকলে `true`; নামাজে স্ট্যাটাস থাকলে `true` |
| 173–183 | `cleanup`: সক্রিয় নোটিফিকেশন ঘুরে (extras `rkind/rid/rdate`) শেষ হয়ে গেলে সরানো |
| 185–189 | `evFrom(intent)` |
| 192–200 | `snooze`: সেটিংয়ের মিনিট পরে `ACTION_SNOOZE_FIRE` (request-code `10_000_000+nid`) |
| 202–207 | `test` নমুনা নোটিফিকেশন |
| 209–278 | `show`: চিহ্নিত হলে বাদ; সেটিং-বন্ধ হলে বাদ; Builder (চ্যানেল)। ধরন অনুযায়ী ৩টি বোতাম (নামাজ: ✓✓/✓/✓; মূল কাজ: উপস্থিত/অনুপস্থিত/স্নুজ; ছোট কাজ: হয়েছে/অফ/স্নুজ; সাধারণ: শেষ/বাদ/স্নুজ); ট্যাপে অ্যাপ খোলে (নামাজে `pray` এক্সট্রা); অ্যালার্ম হলে `fullScreenIntent`, ২ মিনিট `timeoutAfter`, `FLAG_INSISTENT` (শব্দ চলতে থাকে) |

### ৭.১২ `ReminderReceiver.kt` (২৯ লাইন)
`ACTION_FIRE` → `fireDue`; `ACTION_SNOOZE_FIRE` → `show`; `ACTION_DO` → `op` অনুযায়ী `setStatus` / `setPray` / `snooze`; তারপর নোটিফিকেশন বাতিল, `cleanup`, `refreshAll`।

## ৮. রিসোর্স ফাইল

### লেআউট
| ফাইল | কাজ |
|---|---|
| `layout/widget.xml` | ছোট উইজেট: উপরে `TextClock` (১২ ঘণ্টা, `h:mm a`), তারিখ `pw_date`, পরবর্তী নামাজ `pw_info`, বোতাম `pw_back` ‹, `pw_reset` এখন, `pw_fwd` ›; নিচে `widget_img` (সময়রেখার ছবি) |
| `layout/task_widget.xml` | ৫×৩ উইজেট: ডানে `tw_next/tw_task/‹ এখন ›`, মাঝে `tw_clock` (৩৪sp বড় ঘড়ি), বামে `tw_day/tw_wd`; `tw_img` (weight 1.8 = গ্রাফ ~৬৫%); নিচে `task_list` + `task_empty` ও ডানের কলামে `tw_up ▲`, `tw_add ＋`, `tw_down ▼` (তালিকার ধারক `minHeight=72dp`) |
| `layout/task_item.xml` | তালিকার একটি সারি: `item_dot` (●/■/◉), `item_text` (`item_time` + `item_title`), `item_edit` ✎, `item_skip` ✗ (ডিফল্টে `gone`), `item_done` ✓ |
| `layout/pray_choose.xml` | নামাজ-সারির ৫-আইকন মোড: `pc_name` + `pc_m, pc_g, pc_s, pc_q, pc_x` |

### ড্রয়েবল (ভেক্টর)
| ফাইল | চিত্র/ব্যবহার |
|---|---|
| `widget_bg.xml` | উইজেটের হালকা নীল-সাদা গোল-কোণ ব্যাকগ্রাউন্ড (`#F7F9FD`, বর্ডার `#CDD7E3`, radius 18dp) |
| `add_bg.xml` | ＋ বোতামের গাঢ় নীল গোল ব্যাকগ্রাউন্ড |
| `ic_check.xml` | সবুজ ✓ (`#2E7D32`) |
| `ic_check2.xml` | সবুজ ✓✓ (দুটি পাথ) — মসজিদে জামাত |
| `ic_tick_r.xml` | লাল ✓ — একাকি |
| `ic_cross_g.xml` / `ic_cross_r.xml` | সবুজ ✗ কাজা / লাল ✗ পড়া হয়নি/অনুপস্থিত |
| `ic_edit.xml` | নীল ✎ |
| `ic_notif.xml` | সাদা ঘণ্টা — নোটিফিকেশনের ছোট আইকন |

### XML ও মান
| ফাইল | কাজ |
|---|---|
| `xml/prayer_widget_info.xml` | ছোট উইজেট: ৪×২ (`minWidth 250dp, minHeight 110dp`), `updatePeriodMillis=1800000`, resize উভয়মুখী |
| `xml/task_widget_info.xml` | ৫×৩ (`250×200dp`), `resizeMode=horizontal|vertical` |
| `values/strings.xml` | `app_name`, `widget_desc`, `task_widget_desc` |

## ৯. `index.html` — গঠন ও প্রতিটি ফাংশন
ফাইলটি ~303 লাইন; বেশিরভাগ লাইন অত্যন্ত দীর্ঘ (একাধিক ফাংশন একই লাইনে)। "লাইন" মানে এই ফাইলের লাইন।

### ৯.১ লাইন-মানচিত্র
| লাইন | কী আছে |
|---|---|
| 1 | `<!doctype>`, `meta viewport`, `title`, `manifest` (PWA), `theme-color`, আইকন লিংক, `<style>` শুরু |
| 2–3 | CSS (৯.২) এবং `</style>`, মূল `<main>`: নেভ-বার, সেটিংস `<details>`, গ্রাফ, বুকমার্ক, এজেন্ডা, ছোট নোট/খরচ (`#quickArea`), পর্যালোচনা `<footer>` |
| 4 | ডায়ালগ `ydlg`, `pdlg`, `dlg` (কাজের ফর্ম) শুরু |
| 5–10 | ফর্মের বাকি অংশ, `#printout`, `<script>` |
| 11–14 | `$`, `E`, `B`; `days`, `palette`; `db` লোড; `syncNative`, `save` |
| 15–19 | তারিখ-হেল্পার, `pretty`, `today`, `hm/hour`, `series`, `prayer` |
| 23–45 | `occurs`, `slotsOn`, `jobs`, নামাজ-ট্র্যাকার, মূল/ছোট কাজ, ছুটি, `doPrint` |
| 46–69 | ওভারল্যাপ, প্রক্সি, `fillPid`, `migrateOffice`, `parHtml`, `dayItems`, `openPray`, নামাজ-টেবিল, মোড-মেনু |
| 76–103 | ছুটি-UI ও বছরের ফিতা |
| 107–124 | রিমাইন্ডার-UI, ক্যালেন্ডার/উইন্ডো হেল্পার, `lanesOf` |
| 125–140 | সপ্তাহ-মাস-বছরের গ্রাফ, এক দিনের গ্রাফ |
| 152–175 | রপ্তানি/প্রিন্ট-চার্ট, দিন-স্ট্রিপ, স্ক্রল-লিসেনার, ক্লিক-হ্যান্ডলার |
| 180–190 | লেজেন্ড, এজেন্ডা, `render`, `dayCard` |
| 193–210 | সারাংশ, পর্যালোচনা (দৈনিক তালিকা, রুটিন টেবিল) |
| 215–241 | ফর্ম: ক্যালেন্ডার, ট্যাগ, `rules`, `openTask`, সময়-সারি |
| 252–277 | সাপ্তাহিক তালিকা, `printPage`, ব্যাকআপ/আমদানি, `applyPending` |
| 282–298 | নৈমিত্তিক কাজ (নোট) ও খরচ |
| 302 | `updatePlot`, `setInterval` |

### ৯.২ CSS গোষ্ঠী
| নিয়ম | কাজ |
|---|---|
| `*{box-sizing}`, `body`, `main/article/dialog` | সাধারণ ফন্ট (system-ui 16px), পটভূমি `#f1f5fa`, সাদা কার্ড |
| `nav`, `#plus`, `.cp …` | নেভ-বার; `.cp` (কম্প্যাক্ট: ছোট স্ক্রিন বা `?app=1`) → লেবেল (`.lb`) ও `h1` লুকানো, বোতাম ৩৮px আইকন |
| `#agenda`, `.dc`, `.gap` | ৩D স্ক্রল-কার্ড, ফাঁকা-স্লট |
| `.cal`, `.slot`, `label.ch`, `#form …` | ফর্মের ক্যালেন্ডার, সময়-সারি, মোবাইলে লেবেলের নিচে ইনপুট (এক-লাইন-এক-অপশন) |
| `#plotwrap`, `#plot`, `#yaxis` | গ্রাফ ও অক্ষ; `#plot{overflow-x:auto}` |
| `.prl`, `.pb`, `.par`, `.sub`, `.pg` | নামাজ-সারি, মূল-কাজ ও ছোট কাজের কার্ড |
| `.rt …` | রুটিন টেবিল (`td.blk` ডোরাকাটা, `td.off` ছুটি) |
| `.ypage`, `.yrow` | বছরের ফিতার পাতা (210×297 মিমি) ও ফালি (198×46.5 মিমি) |
| `#modeMenu`, `#modeBtn` | মোড-আইকন ও ড্রপ-মেনু |
| `.sticky` | নোটের হলুদ কার্ড |
| `@media print` | `body>*` লুকিয়ে শুধু `#printout` দেখায়; পেজ-ব্রেক; রঙ ধরে রাখা |

### ৯.৩ HTML আইডি (মূল)
| এলাকা | আইডি |
|---|---|
| নেভ-বার | `mode`(লুকানো select), `modeBtn`, `modeMenu`, `anchor`(লুকানো), `exp`, `imp`, `impfile`, `lb`, `png`, `pg`, `pl`, `qn`, `qc`, `py`, `plus` |
| সেটিংস | `lat, lon, tz, method`; রিমাইন্ডার `remOn, remLead, remStyle, remSnooze, remPray, remPrayEnd, remTest, remPerm, remBat`; ছুটি `hFrom, hTo, hLbl, hScope, hAdd, hList` |
| গ্রাফ | `range`, `plotwrap`, `yaxis`, `plot`, `plegend`, `tasklegend`, বুকমার্ক `bkprev, bkdate, bknext, bksave, bkdel, bklist, bkdetail` |
| এজেন্ডা | `agbar, agPrev, agToday, agNext, agenda` |
| ছোট নোট/খরচ | `quickArea, quickNote, quickNotes, quickCost, quickCosts` |
| পর্যালোচনা | `counts, prayrep, routine, autoFin, autoMiss, autoNext` |
| ডায়ালগ | `ydlg(yYear,yMode,yFlip,yPersonal,yTest,yGo,yClose)`, `pdlg(ptitle,popts,pcancel)`, `dlg`/`form` (নিচে) |
| ফর্ম | `titleIn, shortIn, isPar, pidRow, pidSel, pidHint, proxyRow, proxySel, remSel, tagmonth, tagrows, repeat, start, weekbox, mgrid, cal, rmode, until, at, end, chips0, chipsRow0, slotRows, slotAdd, nudge, cat, cats, color, err, del, cancel` |
| প্রিন্ট | `printout` |

### ৯.৪ ফাংশন-সূচি (প্রতিটির কাজ)
| ফাংশন/হেল্পার | লাইন | কাজ |
|---|---|---|
| `lessonIdx` | 59 | `{কাজের id: ক্লাস কার্ডের সংখ্যা}` — নেটিভ (উইজেট)-কে পাঠানো হালকা সূচি, যাতে ভারী `lessons` পাঠাতে না হয় |
| `lessonDates` | 60 | কোন কাজের কোন তারিখে কার্ড আছে (উইজেটের ডকুমেন্ট-আইকনের জন্য) |
| `syncNative` | 61 | পুরো `db` (ভারী `ann`/`lessons` বাদ, তার জায়গায় `lessonIdx`) `AndroidBridge.saveData` দিয়ে Kotlin-এ পাঠায় |
| `save` | 62 | `db`-কে `localStorage`-এ লেখে; স্টোরেজ ব্যর্থ হলে সতর্কবার্তা; তারপর `syncNative()` |
| `date` | 63 | `"YYYY-MM-DD"` → UTC মধ্যরাতের `Date` (সঙ্গে `iso`, `add`, `sat`, `span` হেল্পার: তারিখ→স্ট্রিং, দিন যোগ, সপ্তাহের শনিবার-শুরু, n দিনের তালিকা) |
| `pretty` | 64 | তারিখ → বাংলা "শনি ২৬ ডিসে" (Intl, `bn-BD`) |
| `today` | 65 | ব্যবহারকারীর UTC অফসেট (`#tz`) অনুযায়ী আজকের তারিখ |
| `hm` | 65 | দশমিক ঘণ্টা → "HH:MM" (০–২৪-এ বাঁধা) |
| `hour` | 65 | "HH:MM" → দশমিক ঘণ্টা |
| `prayer` | 67 | তারিখের জন্য ৭টি সময়ের অ্যারে `[ফজর, সূর্যোদয়, যোহর, আসর শাফিঈ, আসর হানাফী, মাগরিব, ইশা]` (সৌর-অবস্থান সূত্র; `#lat,#lon,#tz,#method` ব্যবহার); মান `NaN` হতে পারে |
| `catkey` | 69 | `"cat:"+ক্যাটাগরি` — রঙের কী |
| `occurs` | 71 | কাজ `j` তারিখ `s`-তে ঘটে কি না: `dates` তালিকা; `start` আগে/`until` পরে হলে না; `daily`, `once`, `weekly`(বার), `monthly`(তারিখ) |
| `slotsOn` | 72 | কাজের একাধিক সময় থাকলে প্রতি প্রযোজ্য সময়ের জন্য প্রোটোটাইপ-ভিত্তিক "ভিউ" (`at`, `end`, `sk` ওভাররাইড) ফেরত দেয় |
| `jobs` | 73 | তারিখের সব কাজ (সময়-ভাগসহ প্রসারিত) শুরুর সময়ে সাজিয়ে |
| `key` | 73 | স্ট্যাটাসের কী `(j.sk\|\|j.id)+"@"+s` |
| `waqt` | 77 | তারিখের ৫ ওয়াক্তের পরিসর `{k,nm,c,a,b,mid,id}`: ফজর→সূর্যোদয়, যোহর→আসর(হানাফী), আসর→মাগরিব, মাগরিব→ইশা, ইশা→পরের ফজর (সর্বোচ্চ ২৪) |
| `mkPath` | 78 | ট্র্যাকারের চিহ্নের SVG পাথ: `m` ডাবল-টিক, `g`/`s` টিক, `x`/`q` ক্রস; রং `PST`-এ (সবুজ/লাল); ঐচ্ছিক স্ট্রোক-প্রস্থ |
| `mkSvg` | 79 | `mkPath`-কে আলাদা ছোট `<svg>`-এ মোড়ানো (তালিকা/বোতামে ব্যবহার) |
| `pmark` | 80 | গ্রাফে ওয়াক্তের গোল ডট (নাম, চিহ্ন, ক্লিকযোগ্য `data-pr`); চিহ্নহীন হলে ডাশ-বৃত্ত |
| `isoOk` | 81 | স্ট্রিং বৈধ `YYYY-MM-DD` কি না |
| `pst` | 82 | কাজের (সময়-ভিউসহ) তারিখের স্ট্যাটাস |
| `parOf` | 83 | ছোট কাজের মূল কাজের **স্লট**: মূল কাজের একাধিক সময় থাকলে ছোট কাজের সময়ের আগের সবচেয়ে কাছের স্লট (উপস্থিতি ওই স্লটের) |
| `subsOf` | 84 | মূল কাজের একটি স্লটের ভেতরের ছোট কাজ (শুধু যেগুলোর মূল ওই স্লট) |
| `topJobs` | 85 | গ্রাফের জন্য উচ্চস্তরের কাজ (ছোট কাজ ও ছুটির কাজ বাদ) |
| `holCover` | 87 | ছুটির তালিকার যে এন্ট্রি কাজ ও তারিখ ঢাকে (scope `all`/কাজের id/মূল কাজের id) |
| `offOf` | 88 | কাজ ছুটিতে কি না (শুধু মূল কাজ ও ছোট কাজের জন্য): নিজের স্ট্যাটাস `off`, বা ছুটি-তালিকা, বা মূল কাজের ছুটি |
| `isOff` | 89 | `offOf`-এর বুলিয়ান |
| `hidden` | 90 | তালিকা/সংখ্যায় ধরা হবে না এমন কাজ: ছুটি, অথবা মূল কাজ "অনুপস্থিত" |
| `doPrint` | 93 | অ্যাপে `AndroidBridge.printPage(paper,margin)`; ব্রাউজারে `window.print()` |
| `overlapParents` | 94 | নতুন কাজের সময় যে মূল কাজের ভেতরে পড়ে সেগুলো |
| `proxyOf` | 96 | বাদ পড়া কাজ+তারিখের প্রক্সি কাজ (যে `proxy.of/date` মেলে) |
| `pxMark` | 97 | রুটিন টেবিলে ✗-এর পাশে ↪ (সবুজ = প্রক্সি হয়েছে, কমলা = বাকি) |
| `pxTxt` | 98 | পর্যালোচনার লেখায় " → প্রক্সি তারিখ ✓/(বাকি)" |
| `proxyBit` | 99 | বাদ পড়া সারির ডানে "＋প্রক্সি" বোতাম বা বিদ্যমান প্রক্সির অবস্থা |
| `proxyCands` | 100 | গত ৪৫ দিনের বাদ/বাকি (সময় পার) কাজের তালিকা যেগুলোর প্রক্সি নেই — ফর্মের ড্রপডাউনের জন্য |
| `fillProxy` | 101 | ফর্মের প্রক্সি-ড্রপডাউন ভরে; শুধু "একবার" কাজে দেখায় |
| `fillPid` | 103 | "কোন মূল কাজের অংশ" ড্রপডাউন ভরে, `isPar` হলে লুকায় |
| `pidHint` | 104 | সময় ওভারল্যাপ করলে "এর অংশ করুন" ইঙ্গিত বোতাম |
| `migrateOffice` | 105 | পুরনো `db.office` সেটিংকে মূল কাজে রূপান্তর, পুরনো `cls` কাজকে তার অধীনে, তারপর `office=null` |
| `parHtml` | 106 | মূল কাজ ও তার ছোট কাজের এক-লাইনের সারি (সময় \| নাম+কক্ষ \| ছোট বোতাম) |
| `dayItems` | 110 | দিনের কার্ডের সারির তালিকা: ছোট কাজ বাদে সব কাজ + ওয়াক্তের সারি, সময়ে সাজানো |
| `openPray` | 111 | নামাজের ৫ অপশনের ডায়ালগ খোলে (`#pdlg`) |
| `prayCounts` | 113 | সপ্তাহে প্রতিটি অবস্থার সংখ্যা ও চিহ্নহীন (দিন-পার) সংখ্যা |
| `prayLine` | 114 | সংখ্যাগুলোর এক-লাইন লেখা |
| `prayRep` | 115 | পর্যালোচনায় ৫ ওয়াক্ত × ৭ দিনের নামাজ-টেবিল |
| `prayPrint` | 116 | প্রিন্টের জন্য নামাজের সারাংশ লাইন |
| `modeIcon` | 120 | মোড-বোতামে বর্তমান মোডের আইকন ও শিরোনাম |
| `renderHol` | 127 | ছুটির স্কোপ-ড্রপডাউন ও তালিকা (✕ দিয়ে মোছা) |
| `pad2` | 132 | দুই-অঙ্কে শূন্য-ভরা (সঙ্গে `MN` = মাসের বাংলা নাম) |
| `monthStrip` | 133 | বছরের ফিতার একটি মাসের ফালি (SVG, মিমি-একক): হ্যাচ-প্রান্ত, মাসের শিরোনাম, দিন/বার, ২৪ ঘণ্টা গ্রিড, ৫ ওয়াক্তের রেখা (আগের/পরের দিনের বিন্দুসহ জোড়ার জন্য), ঐচ্ছিক ব্যক্তিগত কাজ/ছুটি/মূল কাজ, ৫ সারির নামাজ-চিহ্ন, উপস্থিতির ২ সারি, মাসের সারাংশ; `tst` থাকলে শুধু শিরোনাম (টেস্ট শিট) |
| `yearSheets` | 149 | দুই পাতার HTML: duplex হলে সামনে জানু–জুন, পেছনে Long-edge-এ ডিসে→জুলাই, Short-edge-এ জুলাই→ডিসে ও প্রতি ফালি ১৮০° ঘোরানো; single হলে ২ পাতায় ১২ মাস |
| `row` | 150 | (ভেতরের) এক ফালির `<div class="yrow"><svg>` |
| `page` | 151 | (ভেতরের) ছয় ফালির `<section class="ypage">` |
| `yearPrint` | 154 | `@page{size:A4 portrait;margin:0}` বসিয়ে `#printout` ভরে `doPrint("A4 portrait",false)` |
| `loadRem` | 158 | রিমাইন্ডার-সেটিং UI-তে ভরা |
| `saveRem` | 159 | UI থেকে `db.rem` লিখে `save()` |
| `nat` | 161 | অ্যান্ড্রয়েড-ব্রিজের ফাংশন কল (ব্রাউজারে বার্তা) |
| `monthShift` | 163 | মাস যোগ-বিয়োগ (১ তারিখে) |
| `addMonths` | 164 | তারিখে মাস যোগ (শেষ দিন ছাঁটা) |
| `winDays` | 166 | মোডভেদে উইন্ডোর দিন সংখ্যা |
| `startFor` | 167 | মোডভেদে শুরুর তারিখ (সপ্তাহ=শনিবার, মাস=১ তারিখ, বছর=১ জানু) |
| `pr2` | 168 | তারিখ → "২৬ ডিসে, ২০২৬" |
| `curStart` | 170 | বর্তমান দৃশ্যের শুরুর তারিখ |
| `dates` | 171 | বর্তমান উইন্ডোর তারিখ-তালিকা |
| `axisG` | 173 | ঘণ্টার বাঁ-অক্ষ (yaxis SVG) |
| `lanesOf` | 175 | সময়ে ওভারল্যাপ করা কাজকে সারিতে (lane) ভাগ করে; `{info:[{j,a,e,l}],L}` |
| `plotG` | 176 | সপ্তাহ/মাস/বছরের গ্রাফের SVG: গ্রিড, তারিখ/মাসের লেবেল, মূল কাজের ছায়া/ছুটি-হ্যাচ/উপস্থিতি-চিহ্ন, কাজের বার (ভেতরে ছোট কাজ), ওয়াক্তের রেখা, ওয়াক্তের ডট, এখনের রেখা |
| `dayInner` | 191 | এক দিনের SVG: কাজের বারের লেবেল শুধু ছোট নাম (সময় ছাড়া) — বারে ধরলে ভেতরে, নইলে ফাঁকা থাকলে পাশে (কাটা হয়ে), নইলে বাদ; বারের টুলটিপে সময়সহ পুরো নাম; `cont=true` হলে মার্জিনহীন |
| `chartSVG` | 204 | রপ্তানি/প্রিন্টের জন্য মোডভেদে গ্রাফ |
| `stamp` | 205 | ফাইলনামের জন্য তারিখ-সময় |
| `repText` | 206 | কাজের পুনরাবৃত্তির লেখা |
| `exportPNG` | 207 | গ্রাফ+তালিকা SVG → canvas → PNG, `deliver` |
| `printChart` | 214 | প্রিন্টের জন্য গ্রাফ SVG |
| `shortName` | 215 | ছোট নাম বা শিরোনামের প্রথম ৪ গ্রাফিম |
| `tag` | 216 | দিনভিত্তিক ট্যাগ |
| `jump` | 217 | অন্য তারিখে যাওয়া (anchor বদলে `render`) |
| `book` | 218 | বুকমার্ক-তালিকা ও দিনের কাজের বোতাম |
| `dayStrip` | 221 | একাধিক দিনকে পাশাপাশি নেস্টেড `<svg>`-এ সাজায় |
| `paintDay` | 222 | দিন-স্ট্রিপ `#plot`-এ বসায় |
| `dayLabel` | 223 | কেন্দ্রের দিনের তারিখ-বার `#range`-এ |
| `drawDay` | 224 | দিন-মোড: ৭ দিনের স্ট্রিপ, এখন (বা ১২টা) মাঝখানে; `keep=true` হলে স্ক্রল ধরে রাখে |
| `rangeLabel` | 226 | `#range`-এর "শুরু — শেষ" লেখা |
| `buildRange` | 227 | সপ্তাহ/মাস/বছরের SVG তৈরি ও স্ক্রল-অবস্থান |
| `legend` | 232 | গ্রাফের নিচের রেখা-লেজেন্ড: ৩ কলামের গ্রিডে রঙিন ডট + নাম (সময় ছাড়া) ও নামাজ-ট্র্যাকারের চিহ্ন-ব্যাখ্যা |
| `cardsHtml` | 234 | তারিখ-পরিসরের দিনের কার্ড |
| `centerDate` | 235 | এজেন্ডায় মাঝের কার্ডের তারিখ |
| `centerOn` | 236 | কার্ডকে মাঝে আনা |
| `fx` | 237 | কার্ডে 3D ঘূর্ণন/স্বচ্ছতা |
| `edges` | 238 | প্রান্ত ছুঁলে ৩০ দিনের আরও কার্ড |
| `render` | 240 | পুরো পুনরায় আঁকা: মোড-আইকন, গ্রাফ (day/range), লেজেন্ড, এজেন্ডা, বুকমার্ক, পর্যালোচনা |
| `dur` | 241 | ঘণ্টা → "২ ঘ ৮ মি" |
| `dayCard` | 242 | এক দিনের কার্ড (কাজ, ওয়াক্ত-সারি, মূল/ছোট কাজ, ফাঁকা-স্লট `＋`, স্ট্যাটাস-ড্রপডাউন, প্রক্সি) |
| `sp` | 243 | (dayCard-এর ভেতরে) ফাঁকা সময়ের `＋` স্লট |
| `summary` | 245 | সপ্তাহের শেষ/বাদ/বাকি সংখ্যা (ছুটি/অনুপস্থিত-মূল-কাজের ছোট কাজ বাদে) |
| `autoLists` | 247 | (পুরনো, এখন অব্যবহৃত) সপ্তাহের তালিকা — মুছে ফেলা যায় |
| `itemTxt` | 248 | (পুরনো, অব্যবহৃত) তালিকার লেখা |
| `jt` | 249 | কাজের এক-লাইন লেখা (মূল › ছোট) |
| `nowH` | 250 | এখনকার দশমিক ঘণ্টা |
| `dailyLists` | 251 | আজ শেষ, আজ বাদ/বাকি পড়া, এবং এখন থেকে পরের ১২ ঘণ্টার কাজ+ওয়াক্ত |
| `nextTxt` | 252 | পরের-১২-ঘণ্টা সারির লেখা |
| `routineHtml` | 253 | রুটিন টেবিল (সপ্তাহ): মূল কাজ ও তার অধীনের ছোট কাজ, ঘরে ✓/✗/○/ছুটি/ডোরাকাটা; ঘরে চাপলে ঘূর্ণি; নিচে উপস্থিতির সারাংশ; `st=true` হলে স্থির (প্রিন্ট) |
| `agg` | 256 | (রুটিন-টেবিলের ভেতরে) একটি কাজের একদিনের সব সময়-স্লটের অবস্থা একত্র: সবগুলো হলে done, সবগুলো বাদ হলে skip, কিছু হলে part (d/n) |
| `autoReview` | 260 | পর্যালোচনার তিন তালিকা + রুটিন টেবিল আঁকে |
| `autoPrint` | 262 | প্রিন্টের জন্য পর্যালোচনা অংশ |
| `refreshReview` | 263 | ছুটি-তালিকা, নোট/খরচ, নামাজ-টেবিল, তালিকা, সারাংশ হালনাগাদ |
| `monthTitle` | 268 | "ডিসেম্বর ২০২৬" |
| `drawCal` | 269 | ফর্মের ক্যালেন্ডার (নির্দিষ্ট তারিখ বাছাই) |
| `heads` | 272 | ক্যালেন্ডারের বারের শিরোনাম |
| `drawMgrid` | 273 | মাসিক পুনরাবৃত্তির ১–৩১ গ্রিড |
| `holders` | 274 | গ্রিডের "দেখার মাস" ইনপুট |
| `tagUI` | 276 | ফর্মের দিনভিত্তিক ট্যাগ-সারি |
| `rules` | 281 | পুনরাবৃত্তির ধরন অনুযায়ী ফর্মের অংশ দেখানো/লুকানো |
| `openTask` | 284 | কাজ-ফর্ম খোলে; ধরন (সাধারণ / অফিস / ছোট কাজ) অনুযায়ী অতিরিক্ত অপশন লুকায় |
| `renderSlots` | 290 | অতিরিক্ত সময়-সারি ও বারের চেকবক্স আঁকে |
| `updP` | 296 | ফর্মে সেদিনের নামাজের সময় দেখায় |
| `m` | 296 | (ছোট হেল্পার) "HH:MM" → মিনিট (সময় সরানোর জন্য) |
| `stepW` | 305 | এজেন্ডা-স্ক্রলের এক ধাপ |
| `slotCard` | 307 | সাপ্তাহিক তালিকা-প্রিন্টের এক দিনের কার্ড (২ ঘণ্টার ঘর) |
| `printPage` | 308 | গ্রাফ-প্রিন্ট বা সাপ্তাহিক-তালিকা-প্রিন্ট `#printout` ভরে `doPrint` |
| `showLB` | 310 | শেষ ব্যাকআপের সময় 💾-এর টুলটিপে |
| `deliver` | 311 | ফাইল নামানো: অ্যাপে `saveFile`, ব্রাউজারে `<a download>` |
| `cleanJob` | 315 | আমদানির সময় কাজ যাচাই-পরিষ্কার (ধরন, তারিখ, রং, সময়, slots, proxy, rem) |
| `applyPending` | 337 | Kotlin-এর অপেক্ষমাণ পরিবর্তন `db`-তে বসায়: কাজ/নামাজের স্ট্যাটাস এবং নোটের `n:id\|পিরিয়ড\|সময়` = `done` বা `pN` (N মিনিট জমা) |
| `cp` | 337 | ছোট স্ক্রিন বা অ্যাপ হলে `body.cp` (কম্প্যাক্ট) ক্লাস |
| `migrateNote` | 342 | পুরনো নোট (`scope/day/parts/done`) → নতুন গঠন (`period/start/times/repeat`) ও `noteLog`-এ রূপান্তর |
| `cleanNote` | 344 | আমদানির সময় নোট যাচাই-পরিষ্কার (সীমা, তারিখ, ধরন) ও `migrateNote` |
| `noteWin` | 345 | নোটের তারিখ `s`-এর পিরিয়ড-উইন্ডো `{a,b}`: `once`=শুরু থেকে অসীম; `day`=ওই দিন; `week`/`days`=শুরু থেকে ৭/N দিনের ব্লক; `month`=ক্যালেন্ডার মাস; `repeat=false` হলে শুধু প্রথম উইন্ডো; শুরুর আগে/শেষ তারিখের পরে `null` |
| `nInst` | 346 | পিরিয়ড-উইন্ডোর অগ্রগতি: `noteLog` থেকে সম্পন্ন বার (`done`), বর্তমান বারে জমা মিনিট (`part`), লক্ষ্য (`times`), `full` |
| `activeInst` | 347 | আজকের তারিখে সক্রিয় ও অসম্পূর্ণ নোট-উইন্ডো |
| `localAt` | 348 | লগের UTC সময় → ব্যবহারকারীর স্থানীয় `{s: তারিখ, h: দশমিক ঘণ্টা}` |
| `noteMarks` | 349 | একটি তারিখের সম্পন্ন-ঘটনা (কখন শেষ) — গ্রাফের ◆ চিহ্নের জন্য |
| `noteBox` | 350 | একটি অসম্পূর্ণ নোটের হলুদ কার্ড: অগ্রগতি, "এবার কত মিনিট", একবার শেষ, মুছুন |
| `noteTop` | 351 | আজকের দিনের কার্ডের ওপরে (সময়-ভিত্তিক কাজের আগে) অসম্পূর্ণ নৈমিত্তিক কাজ |
| `noteDoneList` | 352 | দিনের কার্ডের শেষে সেদিন সম্পন্ন নৈমিত্তিক কাজ (সময়সহ) |
| `noteAct` | 353 | নোটের সব অ্যাকশন (মিনিট-যোগ ফর্ম, একবার শেষ, মুছুন) — এজেন্ডা ও নোট-অংশ দুই জায়গাতেই |
| `catsOf` | 357 | ধরন (আয়/খরচ) অনুযায়ী খাত-তালিকা |
| `drawCats` | 359 | ধরন অনুযায়ী খাত-ড্রপডাউন ও তালিকা; ঋণের ধরনে খাতের বদলে "কার সঙ্গে" নামের ঘর ও পরিচিত নামের ড্যাটালিস্ট |
| `quickDraw` | 363 | অসম্পূর্ণ নোট ও আয়-খরচ-ঋণের সারাংশ: ↓ আসলো, ↑ গেল (এই মাস), = হাতে আছে (মোট), মাসের ভাগ, ঋণ (দেনা/পাওনা ও ব্যক্তিভিত্তিক), খাতভিত্তিক যোগফল, তালিকা |
| `c` | 363 | (quickDraw-এর ভেতরে) টাকা → পয়সায় (পূর্ণসংখ্যা) রূপান্তর |
| `sync` | 367 | (`quickNote` ব্লকের ভেতরে) পিরিয়ড অনুযায়ী "কত দিনের পিরিয়ড" ও "আবার শুরু" ঘর দেখানো/লুকানো |
| `lessonsOf` | 373 | একটি কাজের সব ক্লাস কার্ড |
| `lcBtn` | 374 | কাজের সারির 📋 বোতাম (কার্ডের সংখ্যাসহ) |
| `shortF` | 375 | পিডিএফের পথ থেকে শুধু ফাইলের নাম |
| `hasPdf` | 378 | অ্যান্ড্রয়েড-ব্রিজে পিডিএফ-সুবিধা আছে কি না |
| `pdfSet` | 379 | পিডিএফ-তালিকা বসায়, ড্যাটালিস্ট ও ফোল্ডার-ডায়ালগ হালনাগাদ |
| `pdfRefresh` | 380 | `AndroidBridge.listPdfs()` থেকে তালিকা আনে |
| `pdfGet` | 383 | `AndroidBridge.pdfRender` কে Promise-এ মোড়ায়; ৮টি পৃষ্ঠার ক্যাশ; ২৫ সেকেন্ড টাইমআউট |
| `drawPf` | 384 | পিডিএফ-ফোল্ডার ডায়ালগের তথ্য ও তালিকা |
| `annKey` | 399 | প্যানের বর্তমান পিডিএফ-পৃষ্ঠার মার্কের কী (`ফাইল\|পিডিএফ-সূচক`) |
| `mkPane` | 400 | ক্লাস মোডের একটি প্যানে (পিডিএফ/ধাপ/বোর্ড) বানায়: নিজস্ব ফাইল, পৃষ্ঠা, জুম, আঁকার প্যাড (পিডিএফের মার্ক ও বোর্ড) |
| `AP` | 405 | সক্রিয় প্যান |
| `targetPane` | 406 | রেফারেন্স কোথায় খুলবে: সক্রিয় প্যান পিডিএফ হলে সেটি, নইলে প্রথম দৃশ্যমান পিডিএফ-প্যান |
| `setAct` | 407 | সক্রিয় প্যান বদলায় (ওপর বা নিচের) |
| `paneKind` | 408 | প্যানের ধরন বদলায়: পিডিএফ / ধাপ-লাইন / বোর্ড |
| `clsLayout` | 409 | ক্লাস মোডের চওড়া/সরু বিন্যাস (≥৭৬০px হলে ভাগ করা প্যান পাশাপাশি) |
| `setTool` | 410 | আঁকার টুল (দেখা, কলম, হাইলাইট, রাবার) ও সব প্যানের ক্যানভাসের পয়েন্টার-নিয়ন্ত্রণ |
| `openClass` | 411 | কার্ড খুলে ক্লাস মোড চালু |
| `closeClass` | 412 | ক্লাস মোড বন্ধ ও সংরক্ষণ |
| `gotoStep` | 413 | ধাপে যায় (`ri`: কোন রেফারেন্স; -১ = শেষটি) ও রেফারেন্স খোলে |
| `placeRef` | 414 | বর্তমান ধাপের j-তম রেফারেন্স লক্ষ্য-প্যানে খোলে |
| `gotoRef` | 415 | বর্তমান ধাপের j-তম রেফারেন্সে যায় (পিডিএফ + পৃষ্ঠা) |
| `stepGo` | 416 | ◀◀ ▶▶: আগে ধাপের ভেতরের রেফারেন্সগুলো পরপর, শেষ হলে পরের (আগের) ধাপে |
| `pageGo` | 417 | সক্রিয় পিডিএফ-প্যানে আগের/পরের পৃষ্ঠা |
| `linesHtml` | 418 | ধাপ-ভিউয়ের HTML: শিখনফল, ধাপের লাইন (টিক), রেফারেন্স-চিপ, সব ধাপ, মন্তব্য |
| `renderCls` | 421 | শীর্ষ-লাইন (কার্ড, ধাপ, রেফ), ধাপ-ভিউ ও নিচের বার হালনাগাদ |
| `drawBar` | 422 | নিচের বারের হালনাগাদ: পৃষ্ঠা-সংখ্যা, রেফারেন্স-নম্বর বাটন, প্যানের ধরন-বোতাম, ভাগ-বোতাম, জুম-লেবেল |
| `zLabel` | 423 | সক্রিয় প্যানের জুম-লেবেল ও ＋/－ নিষ্ক্রিয়করণ |
| `showPage` | 424 | প্যানে পিডিএফের বর্তমান পৃষ্ঠা আনে ও দেখায় (ছাপা নম্বর + সমন্বয় = পিডিএফ-সূচক), পরের পৃষ্ঠা আগাম আনে |
| `setZoom` | 430 | সক্রিয় প্যানের জুম (১০০–৩০০%), দেখার কেন্দ্র ধরে রাখে |
| `actPad` | 438 | সক্রিয় প্যানের আঁকার প্যাড (পিডিএফ-মার্ক বা বোর্ড) |
| `goPage` | 444 | 📄 ডায়ালগ থেকে ছাপা নম্বরে লাফ |
| `viewState` | 458 | ক্লাস মোডের বর্তমান অবস্থা (কার্ড, ধাপ, রেফ, ভাগ, সক্রিয় প্যান, টুল, প্রতি প্যানের ধরন/ফাইল/পৃষ্ঠা/জুম) |
| `saveView` | 459 | অবস্থা বদলালে `localStorage["planner-cls-view"]`-এ লেখে (প্রতি ১.৫ সেকেন্ডে, লুকালে ও pagehide-এ) |
| `restoreView` | 460 | অ্যাপ আবার খুললে (২৪ ঘণ্টার মধ্যে) আগের ক্লাস মোড হুবহু ফেরায় |
| `drawLs` | 468 | ক্লাস কার্ড তালিকা-ডায়ালগ আঁকে |
| `openLessons` | 469 | কাজ বেছে কার্ড-তালিকা খোলে |
| `pdfOpt` | 474 | রেফারেন্স-ফর্মের পিডিএফ-ড্রপডাউনের অপশন (তালিকায় না থাকা সংরক্ষিত ফাইলও দেখায়) |
| `refHtml` | 475 | ফর্মে একটি রেফারেন্স-সারি (পিডিএফ, পৃষ্ঠা, মন্তব্য) |
| `stepHtml` | 476 | ফর্মে একটি ধাপের ঘর |
| `numSteps` | 477 | ধাপের ক্রমিক নম্বর |
| `fillSteps` | 478 | ধাপগুলো ফর্মে বসায় |
| `editLesson` | 479 | কার্ড সম্পাদনা/নতুন কার্ডের ফর্ম |
| `collectSteps` | 483 | ফর্ম থেকে ধাপ সংগ্রহ (আগের টিক বজায় রাখে) |
| `en` | 488 | বাংলা অঙ্ককে ইংরেজি অঙ্কে |
| `csvCell` | 490 | CSV ঘর-এস্কেপ |
| `parseTable` | 491 | CSV/ট্যাব-ভাগ লেখা সারি-কলামে ভাঙে (উদ্ধৃতি, কমা/ট্যাব স্বয়ং-চেনা) |
| `refTxt` | 492 | একটি রেফারেন্সকে `ফাইল:পৃষ্ঠা` লেখায় |
| `cardCols` | 493 | বিদ্যমান কার্ড থেকে ছকের ঘর (এক্সপোর্টে আগে-ভরা) |
| `xpRows` | 494 | কাজ/মূল কাজের শুরু থেকে শেষ পর্যন্ত প্রতিটি ক্লাসের (ক্লাস ধরে, তারপর তারিখ ও সময়-স্লট) এক্সপোর্ট-সারি |
| `exportCards` | 497 | কার্ড-ছক CSV নামায় |
| `splitL` | 500 | `;` বা নতুন লাইনে ভাগ |
| `resolvePdf` | 501 | লেখা ফাইলের নাম পিডিএফ-তালিকার সঙ্গে মেলায় (পূর্ণ/আংশিক, অস্পষ্ট হলে ভুল) |
| `parseRefs` | 502 | রেফারেন্স-ঘর পার্স: `ফাইল:পৃষ্ঠা`, `ফাইল:৮০-৮৩`, শুধু `৯০` (আগের ফাইল ধরে) |
| `colMap` | 503 | ছকের কলাম-শিরোনাম চিনে অবস্থান-মানচিত্র বানায় |
| `normDate` | 504 | তারিখ লেখা (ISO বা d/m/y) থেকে ISO |
| `lsPlan` | 505 | ইম্পোর্টের পরিকল্পনা: কোন সারি নতুন/হালনাগাদ/ফাঁকা/ভুল |
| `defF` | 511 | (lsPlan-এর ভেতরে) ক্লাসের সবচেয়ে সাম্প্রতিক কার্ডের প্রথম ফাইল — শুধু পৃষ্ঠা-নম্বর লিখলে এটি ধরা হয় |
| `imShow` | 520 | ইম্পোর্ট-পূর্বরূপ দেখায় |
| `clone` | 531 | গভীর কপি |
| `openOffice` | 532 | অফিস/মাদ্রাসার পিরিয়ড-কক্ষ-রুটিন ডায়ালগ খোলে (সংরক্ষিত বা ডিফল্ট ৬ পিরিয়ড) |
| `ofDraw` | 533 | পিরিয়ড-তালিকা, কক্ষ-চিপ ও রুটিন-গ্রিড আঁকে |
| `roomAdd` | 541 | কক্ষের তালিকায় নতুন কক্ষ |
| `openCell` | 543 | গ্রিডের ঘরের সম্পাদক (শ্রেণি, বিষয়, কক্ষ, আলাদা সময়, আরও বার) |
| `applySched` | 551 | গ্রিড থেকে ছোট কাজ বানায়/হালনাগাদ করে (শ্রেণি+বিষয় = একটি কাজ; আলাদা সময়/কক্ষ = আলাদা স্লট); গ্রিড থেকে বাদ পড়া কাজ গতকাল পর্যন্ত বন্ধ (কার্ড অক্ষত) |
| `cellTxt` | 562 | গ্রিড-ঘর → ছকের লেখা `৯ম ফিজিক্স @কক্ষ ৯:০৫-৯:৪৫` |
| `parseCell` | 564 | ছকের ঘরের লেখা → শ্রেণি, বিষয়, কক্ষ, সময় |
| `ofImport` | 565 | রুটিন-ছক (সারি = পিরিয়ড, কলাম = বার) গ্রিডে বসায়; সংরক্ষণ আলাদা |
| `cleanSched` | 571 | আমদানির রুটিন-ডেটা যাচাই |
| `t` | 571 | (ছোট হেল্পার) স্ট্রিং ছাঁটা |
| `cleanLesson` | 572 | আমদানির সময় কার্ড যাচাই-পরিষ্কার |
| `cleanStrokes` | 573 | মার্ক/বোর্ডের স্ট্রোক যাচাই (রং, প্রস্থ, বিন্দু-সংখ্যা) |
| `calcEval` | 577 | নিরাপদ গাণিতিক পার্সার (eval ছাড়া): + − × ÷ ^ ! %, ইমপ্লিসিট গুণ, sin cos tan (DEG/RAD) ও ইনভার্স, log ln √, π e Ans |
| `peek` | 578 | (parser) পরের টোকেন |
| `E1` | 579 | (parser) যোগ-বিয়োগ |
| `T1` | 580 | (parser) গুণ-ভাগ ও ইমপ্লিসিট গুণ |
| `U` | 581 | (parser) ইউনারি ± |
| `P1` | 582 | (parser) পাওয়ার (ডানমুখী) |
| `PF` | 583 | (parser) ! ও % |
| `arg` | 584 | (parser) ফাংশনের আর্গুমেন্ট |
| `PR` | 585 | (parser) সংখ্যা, বন্ধনী, ধ্রুবক, ফাংশন |
| `calcFmt` | 587 | ফল ১২ গুরুত্বপূর্ণ অঙ্কে, অসীম/NaN হলে null |
| `drawCalc` | 588 | সাধারণ/সায়েন্টিফিক কী-গ্রিড আঁকে |
| `K1` | 588 | (drawCalc-এর ভেতরে) একটি কী-বোতামের HTML |
| `calcShow` | 593 | ক্যালকুলেটর ওভারলে আনে/সাইডে সরায় |
| `calcOut` | 594 | এক্সপ্রেশন ও চলতি ফল দেখায় |
| `calcKey` | 595 | কী-চাপ হ্যান্ডলার (C, ⌫, =, ±, 1/x, 2nd, DEG…) |
| `updatePlot` | 604 | প্রতি ৩০ সেকেন্ডে গ্রাফের এখন-রেখা সতেজ |

**অন্য গুরুত্বপূর্ণ ধ্রুবক:** `series` (৭ সময়ের নাম-রং), `SKYS` (দিনের রং-গ্র্যাডিয়েন্ট), `PR` (৫ ওয়াক্ত: কী-নাম-রং), `PST` (৫ অবস্থা: নাম-রং), `NOM` (সপ্তাহ=৭, মাস=৩০.৪, বছর=৩৬৫ দিন), `PT=16, PH=400, AXW=56, BOT=64` (গ্রাফের আকার), `SEG/gr` (বাংলা গ্রাফিম-বিভাজক), `NP/NPL` (নোটের পিরিয়ড-ধরন ও বাংলা নাম), `fields/labels` (এখন খালি — পুরনো লেখার ঘরের জায়গা), `BAD` (ক্ষতিকর কী-তালিকা), `LB` (শেষ ব্যাকআপের localStorage-কী `prayer-planner-lastbackup`).

### ৯.৫ ইভেন্ট-হ্যান্ডলার (প্রধান)
| হ্যান্ডলার | কাজ |
|---|---|
| `$('plot').onclick` | নামাজ-ডটে ক্লিক → `openPray`; ফাঁকা জায়গায় → ওই তারিখ/সময়ে নতুন কাজ (দিন-মোডে ধারাবাহিক স্ট্রিপের x থেকে দিন+সময় বের করে) |
| `$('plot') scroll` | সপ্তাহ-মাস-বছরে প্রান্ত ছুঁলে `buildRange` দিয়ে আরও দিন; দিনে `DV` বাড়ায় (৩ দিন করে) ও স্ক্রল ঠিক রাখে |
| `$('agenda').onchange` | স্ট্যাটাস-ড্রপডাউন: মূল কাজ done ছাড়া অন্য হলে ছোট কাজের চিহ্ন মুছতে নিশ্চিতকরণ; `db.status` বদলে `save`; মূল কাজ হলে `render(true)` |
| `$('agenda').onclick` | নামাজ-বোতাম, `＋ছোট কাজ`, `＋প্রক্সি`, ফাঁকা-স্লট `＋`, সম্পাদনা |
| `$('routine').onclick` | রুটিন-ঘরে ঘূর্ণি: বাকি → done → skip → (মূল কাজে) off → বাকি |
| `$('form').onsubmit` | যাচাই (নাম, শুরু-শেষ, তারিখ, বার, মাস, শেষ-তারিখ, অতিরিক্ত সময়) → ওভারল্যাপ হলে মূল কাজ জিজ্ঞাসা → `slots` গঠন → কাজ সংরক্ষণ (একই id থাকলে প্রতিস্থাপন) → `save` → `render(true)` |
| `$('exp').onclick` / `impfile.onchange` | ব্যাকআপ রপ্তানি/আমদানি (৪.৩) |
| `quickNote/quickCost onsubmit`, `noteAct` (`quickNotes` ও `agenda`-তে submit/click লিসেনার), `addCat`, `catList onclick` | নোট যোগ, মিনিট যোগ, একবার শেষ, মুছুন; খরচ ও খাত যোগ/মোছা |
| `$('hAdd').onclick`, `$('hList').onclick` | ছুটি যোগ/মোছা |
| `$('py').onclick`, `yGo`, `yTest`, `yClose` | বছরের ফিতার ডায়ালগ |
| `$('modeBtn')`, `$('modeMenu')`, `document click` | মোড-মেনু খোলা/বন্ধ/বাছাই |
| `visibilitychange` | অ্যাপ ফিরে এলে `applyPending` → পরিবর্তন থাকলে `render(true)` |
| `setInterval(updatePlot,30000)` | এখনের রেখা সতেজ |

### ৯.৬ প্রারম্ভিক ক্রম (পাতা খুললে)
1. `db` লোড (`localStorage`) → ডিফল্ট ক্ষেত্র (`pray`, `holidays`, `rem`, `notes`, `expenses`).
2. `migrateOffice()` (পুরনো ডেটা রূপান্তর).
3. সেটিংস `db.settings` থেকে `#lat…` ভরা।
4. `anchor=today()`, `mode='week'`; URL-প্যারামিটার (`mode`, `date`, `edit`, `pray`, `add`) প্রয়োগ।
5. `applyPending()`.
6. `render()` → `syncNative()`.
7. `?edit=` / `?pray=` / `?add=1` থাকলে ফর্ম/ডায়ালগ খোলা।
8. সার্ভিস-ওয়ার্কার (শুধু `http(s)` হলে) ও টাইমার।

## ১০. মূল অ্যালগরিদম

### ১০.১ নামাজের সময়
- `D = JD − 2451545 − lng/360`; সূর্যের গড় অসঙ্গতি `g`, গড় দ্রাঘিমা `q`, প্রকৃত দ্রাঘিমা `L = q + 1.915 sin g + 0.020 sin 2g`, বক্রতা `e = 23.439 − 3.6e‑7·D`, ডিক্লিনেশন `δ = asin(sin e · sin L)`, ঋজু-আরোহণ `RA`, সমীকরণ `q/15 − RA`।
- সূর্য-মধ্যাহ্ন `mid = 12 − eqt + tz − lng/15`.
- ঘণ্টা-কোণ `H(α) = acos((−sin α − sin δ sin φ)/(cos δ cos φ))/15`.
- ফজর = `mid − H(fajrAngle)`; সূর্যোদয় = `mid − H(0.833)`; যোহর = `mid + 1মিনিট`; আসর = `mid + H(−atan(1/(f + tan|φ−δ|)))`, `f=1` শাফিঈ, `f=2` হানাফী; মাগরিব = `mid + H(0.833)`; ইশা = `mid + H(ishaAngle)` (Makkah: মাগরিব+১.৫ ঘণ্টা).
- ওয়াক্তের পরিসর (`waqt`/`Planner.prayers`): ফজর [ফজর, সূর্যোদয়], যোহর [যোহর, আসর-হানাফী], আসর [আসর-হানাফী, মাগরিব], মাগরিব [মাগরিব, ইশা], ইশা [ইশা, min(২৪, পরের ফজর+২৪)]। গ্রাফের গোল ডট ওয়াক্তের মধ্যবিন্দুতে (`mid`)।

### ১০.২ কাজের ঘটনা-নির্ণয়
`occurs(j,d)` → (ছুটি `isOff`) → `slotsOn` (সময়-ভাগ) → `jobs(d)`.
- একই কাজের একাধিক সময়: `slots[i].days` খালি = সব; নইলে সেদিনের বার তালিকায় থাকতে হবে। `weekly` কাজের `week` = সব সময়ের বারের সংযোগ।
- ছোট কাজ: `parOf(j,s)` মূল কাজ সেদিন ঘটলে ছোট কাজ তার ভেতরে; নইলে সাধারণ কাজ।
- ছুটি `offOf`: মূল কাজের নিজের স্ট্যাটাস `off` অথবা `holidays`-এর তালিকায় পড়লে; ছোট কাজ মূল কাজের ছুটি উত্তরাধিকার সূত্রে পায়।
- `hidden`: ছুটি অথবা মূল কাজ `skip` (অনুপস্থিত) হলে ছোট কাজ সংখ্যা/তালিকায় বাদ।

### ১০.৩ সারি-ভাগ (`lanesOf`)
শুরুর সময়ে সাজিয়ে প্রতিটির জন্য প্রথম সারি যার শেষ ≤ এর শুরু; না মিললে নতুন সারি। শেষ নেই এমন কাজকে সর্বনিম্ন ০.২৫ ঘণ্টা ধরে। ফল: সারির সংখ্যা `L`; বারের প্রস্থ `bw/L`.

### ১০.৪ উইজেটের সময়রেখা (বিটম্যাপ)
কেন্দ্র `c = এখন + shift`; উইন্ডো `[c−12, c+12]`; `x(h) = (h − ws)/24 × প্রস্থ`; আকাশ — প্রতি দিনের জন্য `SKY` জোড়া ধরে ছোট রেখা-গ্র্যাডিয়েন্ট আয়তক্ষেত্র, উইন্ডোর সঙ্গে ছাঁটা। কাজ — `Planner.today(date)` দিন-সূচক `di` অনুযায়ী `di*24 + ঘণ্টা`; ৩ সারির বেশি হলে শেষ সারিতে মিশে। নামাজ — `levels[i%4]`-এ লেবেল। উচ্চতা-গুণক `vf = ((bw*ratio) − 86)/84` (১–২.৬).

### ১০.৫ রিমাইন্ডার-সময়সূচি
`events()` → `reschedule()`: সবচেয়ে কাছের ভবিষ্যৎ ঘটনায় `setExactAndAllowWhileIdle(RTC_WAKEUP)` → `ReminderReceiver(ACTION_FIRE)` → `fireDue()`: সময়-পাওয়া (−১৫ মিনিট…+২০ সেকেন্ড) ও `fired`-এ নেই এমনগুলো `show`; `fired`-এ চাবি রেখে ডুপ্লিকেট এড়ানো; ২ দিনের পুরনো চাবি ছাঁটা।

### ১০.৬ বছরের ফিতার জ্যামিতি
- পাতা A4 খাড়া (210×297); মার্জিন উপরে-নিচে ৯, দুই পাশে ৬ মিমি; ৬ ফালি × ৪৬.৫ মিমি; প্রতি ফালি ১৯৮ মিমি চওড়া।
- ফালির ভেতরে: দুই প্রান্তে ৬ মিমি ডোরাকাটা আঠার অংশ; বাকি ১৮৬ মিমি-তে `LM=6` বামে ও দিনের প্রস্থ `DW = (198 − 2·LM)/দিন-সংখ্যা`। বাঁ ৬ মিমি-তে ওয়াক্ত-লেবেল।
- নামাজের রেখা আগের মাসের শেষ দিন ও পরের মাসের প্রথম দিনের বিন্দু পর্যন্ত টানা (`vals=[আগের, মাসের দিনগুলো, পরের]`; `cx(i-1)`), তাই জোড়ায় রেখা বিচ্ছিন্ন দেখায় না। (বাস্তবে কাগজে মিলিয়ে দেখা দরকার)।
- দুই-পাশের জোড়া: Long-edge-এ পেছনের সারি ক্রমে [ডিসে, নভে, অক্টো, সেপ্টে, আগস্ট, জুলাই]; Short-edge-এ [জুলাই…ডিসে] ও প্রতি ফালি ১৮০° ঘোরানো। কারণ: ফালিগুলো পাশাপাশি আঠা দিয়ে জুড়ে ফিতা উল্টালে পেছনে জুলাই→ডিসেম্বর সোজা পড়তে হবে।
- ডিফল্টে শুধু নামাজ; `#yPersonal` টিক দিলে ব্যক্তিগত কাজ, মূল কাজ, ছুটি, উপস্থিতি।

### ১০.৭ দিন-স্ট্রিপ (ধারাবাহিক দিন-মোড)
`DV={first,n,w}`; প্রতিটি দিন `w = #plot-এর প্রস্থ` চওড়া নেস্টেড `<svg x=i*w>` (ক্লিপ হয়); শুরুতে `scrollLeft = দিনের সূচক*w + h*w/24 − প্রস্থ/2` — "এখন" মাঝে ও ±১২ ঘণ্টা দৃশ্যমান। প্রান্ত ০.৯*w-র কাছে এলে ৩ দিন যোগ; বাঁয়ে যোগ করলে স্ক্রল `+3*w` সামঞ্জস্য।

### ১০.৮ উইজেট-তালিকা `TaskRows`
`Planner.today` → স্ট্যাটাস খালি; মূল কাজ ছাড়া ছোট কাজ কেবল মূল কাজ `done` হলে; সময়ে সাজানো। নামাজ — `a ≤ এখন` ও স্ট্যাটাস খালি। ভোরে — গতকালের শেষ ওয়াক্ত (ইশা) চিহ্নহীন থাকলে সবার ওপরে।

## ১১. ফিচার-ভিত্তিক সম্পূর্ণ প্রবাহ

### ১১.১ নতুন কাজ যোগ
`＋` → `openTask(today,'06:00')` → ফর্ম (নাম, ছোট নাম, ট্যাগ, মূল কাজ টিক/অংশ, প্রক্সি, রিমাইন্ডার, পুনরাবৃত্তি, তারিখ/বার/মাস/ক্যালেন্ডার, সময়সীমা (ডিফল্ট *শেষ নেই*), শুরু-শেষ, অতিরিক্ত সময়, ক্যাটাগরি, রং) → `onsubmit` → `db.jobs` → `save` → `render`.

### ১১.২ ছোট কাজ ও উপস্থিতি
মূল কাজে `parent=true`; ছোট কাজে `pid`. মূল কাজে "✓ উপস্থিত" দিলে ছোট কাজের ড্রপডাউন সক্রিয়; "অনুপস্থিত"/"ছুটি"/বাকি করলে ওই দিনের ছোট কাজের চিহ্ন মুছতে নিশ্চিতকরণ চায়।

### ১১.৩ প্রক্সি
`skip` সারিতে `＋প্রক্সি` → একই নাম/রং/সময়ের নতুন একবারের কাজ, `proxy:{of,date}`, `short='প্রক্সি'`; তারিখ ডিফল্ট পরের দিন।

### ১১.৪ নামাজ ট্র্যাকার
গ্রাফে ডট বা তালিকার সারির `◌` বোতামে ক্লিক → `openPray(id)` ডায়ালগ → ৫ অবস্থা + মুছুন → `db.pray[id]`.

### ১১.৫ নৈমিত্তিক কাজ (নোট)
ফর্ম: লেখা, প্রতিবার মিনিট, পিরিয়ডে কতবার, কখন দেখাবে (যেকোনো সময়/প্রতিদিন/সাপ্তাহিক/মাসিক/নির্দিষ্ট কয়েক দিন), শুরুর তারিখ, "শেষ হলে আবার শুরু" (পুনরাবৃত্তি), শেষ তারিখ (ঐচ্ছিক)। উইন্ডো `noteWin()`; অগ্রগতি `noteLog`। "এবার কত মিনিট" → `part` যোগ; জমা মিনিট ≥ প্রতিবারের মিনিট হলে নিজে `done`; "একবার শেষ" → সরাসরি `done`। `done` সংখ্যা ≥ `times` হলে ওই উইন্ডোতে নোট সম্পূর্ণ, তালিকা থেকে সরে; পরের উইন্ডো (পুনরাবৃত্তি থাকলে) নতুন করে শুরু। আজকের দিনের কার্ডে ও নোট-অংশে অসম্পূর্ণগুলো থাকে; সম্পন্ন বার সেদিনের কার্ডে সময়সহ এবং গ্রাফে ◆ চিহ্ন হিসেবে।

### ১১.৬ খরচ
`{day,text,cat,amount}`; খাত `db.expCats` থেকে ড্রপডাউনে বাছা; নতুন খাত যোগ ও ✕ দিয়ে সরানো (আগের খরচ অক্ষুণ্ণ); মাসের মোট ও খাতভিত্তিক যোগফল `Math.round(amount*100)` যোগ করে `/100`।

### ১১.৭ ব্যাকআপ
রপ্তানি: `deliver(blob,'prayer-planner-backup-<stamp>.json')` (অ্যাপে `saveFile`→Downloads). আমদানি: ৪.৩।

### ১১.৮ প্রিন্ট
`doPrint(paper,margin)` → অ্যাপে `PrintManager` (সিস্টেম ডায়ালগ); ব্রাউজারে `window.print()`. CSS `@media print` শুধু `#printout` দেখায়।

### ১১.৯ নোটিফিকেশনের বোতাম
`ReminderReceiver(ACTION_DO)` → `Planner.setStatus/setPray` → (ops) → অ্যাপ জাগলে JS-এ প্রয়োগ।

## ১২. সীমাবদ্ধতা, ঝুঁকি ও জানা সমস্যা
- **অপরীক্ষিত অংশ:** Kotlin কম্পাইল ও বাস্তব ফোনে চালানো, প্রিন্ট ডায়ালগের কাগজের আকার, ফিতার জোড়া ও duplex, রিমাইন্ডার/অ্যালার্ম ও উইজেটের মাপ-নির্ভর চেহারা।
- `localStorage` ও `SharedPreferences`-এর `db` অনুলিপি সময়ে সময়ে ভিন্ন হতে পারে; সবসময় JS-এর `db` প্রধান। উইজেট থেকে বদলানো ডেটা অ্যাপ না খোলা পর্যন্ত `ops`-এ থাকে।
- আমদানি **মেশায়, মুছে না**: ব্যাকআপে নেই এমন কাজ ফোনে থেকে যায়। পুরো প্রতিস্থাপন চাইলে সরাসরি `localStorage` মুছে লোড করতে হবে (বা আমদানিতে "প্রতিস্থাপন" মোড যোগ করতে হবে)।
- অ্যান্ড্রয়েড উইজেটে আঙুল-স্ক্রল (অনুভূমিক) নেই; তাই ‹ › বোতাম। তালিকা ▲ ▼।
- ব্যাটারি-সীমা/Autostart (বিশেষত MIUI) রিমাইন্ডার ও মিনিট-টাইমার থামাতে পারে।
- সাইনিং-কীর পাসওয়ার্ড সোর্সে; Private রিপো ছাড়া ব্যবহার ঝুঁকিপূর্ণ।
- `autoLists`, `itemTxt`, `fields/labels`, `cls`, `office` — পুরনো অব্যবহৃত বা ফলব্যাক কোড (নিরাপদে ছাঁটা যায়, তবে ব্যাকআপ-সামঞ্জস্য ভাবুন)।
- নামাজের সময় সূত্র-ভিত্তিক; স্থানীয় মসজিদের সময়সূচির সঙ্গে মিনিটের পার্থক্য হতে পারে। উচ্চ অক্ষাংশে `NaN` সামলাতে হবে।
- ছুটি `holidays`-এ তালিকা-ভিত্তিক; সরকারি ছুটির তালিকা আগে থেকে ভরা নেই।
- `date()`-এর ওপর নির্ভর: সব তারিখ UTC-মধ্যরাতে ধরা, `today()` ব্যবহারকারীর `tz` যোগ করে।

## ১৩. আরও যা করা যেত (অপশন)
**ডেটা ও সিঙ্ক:** Room/SQLite-এ ডেটা সরানো; Google Drive/Dropbox/WebDAV ক্লাউড-ব্যাকআপ; সাপ্তাহিক স্বয়ংক্রিয় ব্যাকআপ (WorkManager); আমদানিতে "প্রতিস্থাপন বনাম মেশানো" নির্বাচন; এনক্রিপ্টেড ব্যাকআপ।
**কাজ:** নোটকে একটি ক্লিকে সময়-নির্ধারিত কাজে রূপান্তর; সাব-টাস্কের টেমপ্লেট; ট্যাগ/ফিল্টার/অনুসন্ধান; ক্যালেন্ডার (ICS) আমদানি-রপ্তানি; পুনরাবৃত্তিতে "প্রতি N সপ্তাহ"; ছুটি সরকারি তালিকা থেকে বাছাই।
**নামাজ:** আরও পদ্ধতি/মাযহাব-সেটিং; জুমুআ আলাদা; কিবলা কম্পাস; আযান-অডিও; হিজরি তারিখ; রমযানের সাহরি-ইফতার; মাসিক নামাজ-পরিসংখ্যান-চার্ট; কাজা-ব্যবস্থাপনা।
**উইজেট:** অন্য আকার (২×২ নামাজ-কাউন্টডাউন); Jetpack Glance/Compose; ডার্ক থিম; উইজেট থেকে সরাসরি নোট/খরচ যোগ।
**রিমাইন্ডার:** পুনরাবৃত্ত রিমাইন্ডার; স্থান-ভিত্তিক; Do-Not-Disturb-সম্মান; বিভিন্ন কাজে আলাদা রিংটোন।
**UI:** নিচের ট্যাব-বার (আজ, গ্রাফ, রুটিন, সেটিংস); সোয়াইপে শেষ/বাদ; ডার্ক মোড; অ্যাক্সেসিবিলিটি (TalkBack) ও বড় ফন্ট; আন্তর্জাতিকীকরণ (ইংরেজি); PWA হিসেবে iOS।
**প্রিন্ট:** বছরের ফিতার আকার (A3, ছোট/বড়), ছাপার আগে প্রিভিউ, পাতার সংখ্যা ও রং-ধূসর বিকল্প, QR-সংযোগ।
**ইঞ্জিনিয়ারিং:** `index.html`-কে মডিউলে ভাগ (TypeScript + Vite), ইউনিট টেস্ট (গণনা, `occurs`, `lanesOf`), Playwright E2E, Kotlin টেস্ট, ProGuard/R8, Play-সাইনিং, CI-তে lint, ডেটা-স্কিমা ভার্সনিং (`version` + মাইগ্রেশন), একক-সত্য: HTML-এ সব নিয়ম রেখে Kotlin কেবল WebView-এ সেগুলো চালানো (Headless) যাতে দুই জায়গায় কোড না থাকে।
**খরচ:** বাজেট, ক্যাটাগরি-চার্ট, CSV রপ্তানি, মাসিক তুলনা, রিকারিং খরচ।

## ১৪. কীভাবে নিজে আপডেট করবেন (রেসিপি)
1. **কাজের নতুন ক্ষেত্র যোগ (যেমন `priority`):** (ক) ফর্মে ইনপুট `<label>`; (খ) `openTask` এ মান ভরা; (গ) `onsubmit`-এ অবজেক্টে লেখা; (ঘ) `cleanJob`-এ যাচাই; (ঙ) Kotlin লাগলে `Planner.Job` ও `load()`-এ পার্স।
2. **নতুন নামাজ-অবস্থা:** `PST`-এ কী যোগ; `mkPath`-এ আকার; `openPray`-এর বোতাম স্বয়ংক্রিয়; Kotlin-এ `pray_set`-এর বৈধ তালিকা (`TaskActionActivity`) ও `pray_choose.xml`-এ আইকন; আমদানির রেগুলার এক্সপ্রেশন (`PST[...]`) নিজে মানে।
3. **নতুন গণনা-পদ্ধতি:** JS `prayer()`-এর মেথড-টেবিল ও `#method` অপশন; Kotlin `PrayerCalc.METHODS`.
4. **ডিফল্ট শহর বদল:** `index.html`-এর `#lat/#lon/#tz` মান; `Prefs.load`-এর ডিফল্ট।
5. **রং/ডিজাইন:** CSS-এর হেক্স; উইজেটে `widget_bg.xml`, `WidgetRenderer.SKY`.
6. **উইজেটে নতুন বোতাম:** `task_widget.xml`-এ `<TextView id>`; `TaskWidgetProvider.update`-এ `setOnClickPendingIntent` (অনন্য request-code); প্রয়োজনে `onReceive`-এ অ্যাকশন।
7. **নতুন নোটিফিকেশন-ঘটনা:** `Reminders.events()`-এ `Ev` যোগ; `show()`-এর `when`-এ বোতাম; `ReminderReceiver`-এর `when(op)`.
8. **সংস্করণ/প্যাকেজ বদল:** `app/build.gradle.kts` (`applicationId` বদলালে নতুন অ্যাপ হিসেবে ইনস্টল হবে, ডেটা আলাদা)।
9. **GitHub-এ আপলোড:** পুরো `PlannerApp` ফোল্ডারের ভেতরের ফাইল রিপোজিটরির মূলে; `.github/workflows/` ও `app/planner.p12` যেন যায়।
10. **পরীক্ষা:** ব্রাউজারে `index.html` খুলে DevTools কনসোল; Playwright স্ক্রিপ্টে `localStorage` ভরে `page.evaluate`; Android-এ `adb logcat`.

## ১৫. পরিশিষ্ট

### ১৫.১ Intent-extras ও অ্যাকশন
| নাম | কোথায় | অর্থ |
|---|---|---|
| `mode, add, edit, date, pray` | `MainActivity` Intent | URL-প্যারামিটারে রূপান্তর |
| `op` = `done, skip, pray_m, pray_set, pray_open, pray_close, edit` | `TaskActionActivity` | উইজেট-অ্যাকশন |
| `id, date, v` | ঐ | কাজের sid/ওয়াক্ত-কী, তারিখ, অবস্থা-মান |
| `ACTION_REFRESH`, `ACTION_SHIFT(delta,reset)` | `PrayerWidgetProvider` | মিনিট-হালনাগাদ; সময়রেখা সরানো |
| `ACTION_SCROLL(delta)` | `TaskWidgetProvider` | তালিকা স্ক্রল |
| `REMIND_FIRE`, `REMIND_DO(op,v,kind,id,date,nid,title,text,color,style,role)`, `REMIND_SNOOZE_FIRE` | `ReminderReceiver` | রিমাইন্ডার |

### ১৫.২ PendingIntent request-code
| কোড | ব্যবহার |
|---|---|
| 0 | মিনিট-টাইমার (`REFRESH`) |
| 77 | রিমাইন্ডার-টাইমার (`FIRE`) |
| 1000+id | ছোট উইজেটের ছবি → অ্যাপ |
| 2000+id*2, 2001+id*2 | একত্রিত উইজেটের গ্রাফ→অ্যাপ, ＋→নতুন কাজ |
| 3000+id | তালিকা-টেমপ্লেট |
| 4000+id*3+{0,1,2} | ছোট উইজেটের ‹ এখন › |
| 5000+id*4+{0,1,2} | একত্রিত উইজেটের ‹ এখন › (ঘড়ি = 5001) |
| 6000+id*2, 6001+id*2 | ▲ ▼ |
| `(nid&0xFFFFF)*8+idx` | নোটিফিকেশনের বোতাম |
| `nid` | নোটিফিকেশনে ট্যাপ → অ্যাপ |
| `10_000_000+nid` | স্নুজ |

### ১৫.৩ নোটিফিকেশন-চ্যানেল
| আইডি | নাম | আচরণ |
|---|---|---|
| `tasks_n` | কাজের রিমাইন্ডার | HIGH, ডিফল্ট নোটিফিকেশন-শব্দ, ভাইব্রেশন `[0,300,200,300]`, নীল লাইট |
| `tasks_a` | অ্যালার্ম | HIGH, অ্যালার্ম-রিংটোন (`USAGE_ALARM`), `[0,700,300,700,300,700]`, লাল লাইট; ইনসিসটেন্ট + fullScreenIntent |
| `prayer` | নামাজের সময় | HIGH, ডিফল্ট শব্দ, সবুজ লাইট |

### ১৫.৪ রঙের তালিকা
ফজর `#3949ab`, সূর্যোদয় `#ff6d00`/`#f07819`, যোহর `#a77500`/`#c79100`, আসর `#00897b` (হানাফী) ও `#e65100`/`#cf500d` (শাফিঈ), মাগরিব `#d50000`, ইশা `#6a1b9a`; সবুজ চিহ্ন `#1b8a3a`, লাল `#d32f2f`; "এখন" `#8b0000`; নীল থিম `#24396c`/`#172444`; ছুটি-হ্যাচ `#8d99ae`, মূল-কাজ-ছায়া কাজের রং ১৪% অস্বচ্ছতায়।

### ১৫.৫ JavaScript → Kotlin ব্রিজ
| মেথড | কাজ |
|---|---|
| `saveData(json)` | `db` অনুলিপি + সেটিংস + উইজেট হালনাগাদ |
| `takePending()` | অপেক্ষমাণ পরিবর্তন (JSON) |
| `saveFile(name,mime,base64)` | Downloads-এ ফাইল |
| `printPage(paper,margin)` | সিস্টেম প্রিন্ট |
| `openNotifSettings()`, `openBatterySettings()`, `testNotification()` | সেটিংস ও পরীক্ষা |


## ১৬. উইজেটে নৈমিত্তিক কাজ, ◆ চিহ্ন ও আয়-খরচ (সর্বশেষ পরিবর্তন)
> এই অংশের Kotlin/XML পরিবর্তন কম্পাইল ও ফোনে চালিয়ে দেখা হয়নি; JavaScript অংশ ব্রাউজারে পরীক্ষিত।

### ১৬.১ আচরণ
- **উইজেটের তালিকা:** নৈমিত্তিক কাজ (ফিক্সড সময় নেই) সবসময় তালিকার **একদম ওপরে**, তারপর সময়-ভিত্তিক কাজ ও নামাজ। সারিতে ◆ (টিল), "সময় নেই · ২/৩ বার · ১০/৩০ মি" ও নাম। ✓ = একবার শেষ (শেষ হলে সারি সরে যায়); ✎ বা নামে চাপলে অ্যাপ খুলে ছোট-নোট-ফর্ম। মিনিট ভাগ করে যোগ অ্যাপ থেকে।
- **শেষের চিহ্ন:** উইজেটের সময়রেখায় (ছোট ও একত্রিত দুটোতেই) শেষ হওয়ার সময়ে টিল ◆ (সাদা কিনারা) — ব্যান্ডের নিচের দিকে।
- **বোতাম:** ডান কলামে ▲ ▼ (স্ক্রল), ＋ (নতুন কাজ), 📝 (ছোট নোট), 💰 (আয়/খরচ); 📝/💰 অ্যাপ খুলে নির্দিষ্ট ফর্মে নেয় (`quick=note|cost`)।
- **আয়-খরচের সারাংশ:** ডান কলামের নিচে ৮sp লেখা: সবুজ `↓৳আয়` ও লাল `↑৳খরচ`, নিচের লাইনে `= ৳বাকি` (চলতি মাস)। ট্যাপে আয়-খরচ ফর্ম।
- **তালিকা-অনুপাত:** তালিকা ≈ ৭৮% (weight 3.6) ও ডান কলাম ≈ ২২% (weight 1); সারির আইকন ৩২dp, লেখা ১৪sp/১০sp — নাম-সময়ের জন্য বেশি জায়গা।
- **অ্যাপের ভেতরে:** আজকের কার্ডে অসম্পূর্ণ নৈমিত্তিক কাজ **ওপরে**, সম্পন্নগুলো কার্ডের নিচে সময়সহ।
- **আয়-খরচ ফর্ম:** ধরন (↑ খরচ / ↓ আয়) অনুযায়ী খাত-ড্রপডাউন (`expCats`/`incCats`); মাসের আয়, খরচ ও বাকি ছোট ফন্টে।

### ১৬.২ নতুন/বদলানো কোড
| ফাইল | কী |
|---|---|
| `Planner.kt` | `NoteInst`, `Mark`, `dbObj`, `isoFmt`, `epochDay`, `nextMonthFirst`, `noteWin` (JS-এর `noteWin`-এর সমতুল্য: once/day/week/month/days, `repeat`), `notes(ctx,date)` (অসম্পূর্ণ নোট), `noteDone(ctx,id,pa)` (noteLog + `n:` অপশন), `doneMarks(ctx)` (◆-এর সময়), `fin(ctx,date)` (মাসের আয়/খরচ) |
| `WidgetRenderer.kt` | `money(v)`; `render()`-এ ◆ আঁকা (ঘণ্টা = `(atMs + tz − মধ্যরাত)/৩৬০০০০০`) |
| `TaskRows.kt` | `Row.note`; নোট সারি `t=-100` — সবার ওপরে |
| `TaskListService.kt` | নোট-সারি (◆, অগ্রগতি, ✓ `note_done`, ✎ `quick`) |
| `TaskActionActivity.kt` | `note_done`, `quick` অপ |
| `TaskWidgetProvider.kt` | `tw_task`-এ "◆N বাকি", `tw_fin` (রঙিন Spannable), `tw_note`/`tw_cost` PendingIntent (request-code `2100+id*2`, `2101+id*2`) |
| `MainActivity.kt` | `quick` extra → URL `&quick=` |
| `layout/task_widget.xml` | ডান কলাম পুনর্বিন্যাস, নতুন আইডি `tw_note`, `tw_cost`, `tw_fin` |
| `layout/task_item.xml` | ছোট আইকন-সারি ও ফন্ট |
| `index.html` | আয়-খরচ (`type`, `incCats`, `catsOf`), `noteTop/noteDoneList`, `applyPending`-এ `n:` অপ, `?quick=` প্যারামিটার, আমদানি-যাচাই |


## ১৭. ক্লাস কার্ড, পিডিএফ ভিউয়ার, বোর্ড ও ক্যালকুলেটর
> Kotlin অংশ (`PdfStore.kt`, ব্রিজ-মেথড) কম্পাইল ও ফোনে চালিয়ে দেখা হয়নি। JavaScript অংশ ব্রাউজারে নকল-ব্রিজ দিয়ে পরীক্ষিত (কার্ড তৈরি, ধাপ/পৃষ্ঠা-নেভিগেশন, মার্ক আঁকা, সমন্বয়, বোর্ড, ক্যালকুলেটর, আমদানি-যাচাই)।

### ১৭.১ ব্যবহার
- **কার্ড তৈরি:** যেকোনো কাজ/ক্লাসের সারিতে 📋 (সংখ্যাসহ) অথবা নেভ-বারের 📋 ক্লাস কার্ড → কাজ বাছুন → ＋ নতুন কার্ড। ঘর: টপিক, শ্রেণি, ইউনিট, পাঠ, সেশন, শিখনফল, উপকরণ, ধাপ (নাম, মিনিট, ছোট লাইন, রেফারেন্স = পিডিএফ + ছাপা পৃষ্ঠা + মন্তব্য), ক্লাসের পরে মন্তব্য। "NCTB ধাপ দিয়ে ভরুন" ৮টি ধাপ বসায়: ভূমিকা, পূর্বজ্ঞান যাচাই, উপস্থাপন, অনুশীলন, শিখন যাচাই, ফিডব্যাক, সারসংক্ষেপ, সমাপ্তি।
- **ক্লাস মোড (▶ শুরু):** ফুল-স্ক্রিন; ট্যাব 📖 পৃষ্ঠা / ☰ ধাপ / ✎ বোর্ড। বড় পর্দায় (≥৭৬০px) ধাপ ও পৃষ্ঠা পাশাপাশি।
- **নিচের বোতাম (মিউজিক-প্লেয়ারের মতো):** `◀◀` আগের রেফারেন্স/ধাপ, `◀` আগের পৃষ্ঠা, `▭/⛶` ছোট (অর্ধেক পর্দা)/বড়, `▶` পরের পৃষ্ঠা, `▶▶` পরের রেফারেন্স/ধাপ, `🖩` ক্যালকুলেটর।
- **একটি ধাপে একাধিক রেফারেন্স:** `▶▶` প্রথমে ধাপের রেফারেন্সগুলো ক্রমে (পিডিএফ ও পৃষ্ঠাসহ) দেখায়, শেষ হলে পরের ধাপের প্রথম রেফারেন্সে যায়; `◀◀` উল্টো দিকে (আগের ধাপে শেষ রেফারেন্সে)। `◀ ▶` শুধু বর্তমান পিডিএফের পৃষ্ঠা বদলায়। সরাসরি লাফ দিতে পৃষ্ঠার ওপরের চিপ-সারি (`১. class9 · পৃ. ৪৫ | ২. sci · পৃ. ৩`) বা ☰ ধাপ ট্যাব ব্যবহার করুন। ওপরের শিরোনাম-বোতামে সবসময় `📖 ফাইলের নাম ▸ পৃষ্ঠা N / মোট` বড় করে দেখায় (চাপলে পৃষ্ঠায় লাফ)।
- **রেফারেন্স-ফর্ম:** পিডিএফ বাছতে পুরো-প্রস্থ ড্রপডাউন (ফোল্ডার বাছা থাকলে; নইলে নাম লেখার ঘর), তার নিচে বড় ও মোটা অক্ষরের "পৃষ্ঠা নম্বর" ঘর (~৩৮%) ও ছোট "মন্তব্য" ঘর (~২৫%, টেনে বড়-ছোট করা যায়)।
- **টুল-সারি:** 👆 দেখা/স্ক্রল, ✎ কলম, 🖍 হাইলাইট, ⌫ রাবার, রং, ↶ পূর্বাবস্থা, 🗑 সব মুছুন, 🔍＋ জুম ইন ও 🔍－ জুম আউট (১০০/১২৫/১৫০/২০০/২৫০/৩০০%; সীমায় বোতাম নিষ্ক্রিয়, ঘুরে ১০০%-এ ফেরে না), ⇄ নম্বর মেলান।
- **দুটি আলাদা কাজ:** (১) ওপরের `📖 ফাইল ▸ পৃষ্ঠা N` বোতাম = "পৃষ্ঠায় যান": বইয়ের ছাপা নম্বর লিখে সেই পৃষ্ঠায় লাফ। (২) `⇄ নম্বর মেলান` = প্রতি বইয়ে একবারের সমন্বয়: এখন পর্দার পৃষ্ঠায় বইয়ে যে নম্বর ছাপা আছে সেটি লিখলে ছাপা নম্বর ↔ পিডিএফ-ক্রমের পার্থক্য সংরক্ষিত হয়; "মিল মুছুন" দিয়ে সমন্বয় বাতিল।
- **ছাপা নম্বর বনাম পিডিএফ-ক্রম:** বইয়ে ছাপা নম্বর ও পিডিএফের পৃষ্ঠা-ক্রম আলাদা হয়। `#` চেপে এই পৃষ্ঠায় ছাপা নম্বর লিখলে সমন্বয় (`pdfOff`) ফাইলভিত্তিক সংরক্ষিত হয়; রেফারেন্সে সবসময় ছাপা নম্বর দিন।
- **মার্ক:** পিডিএফ ফাইল অক্ষুণ্ণ; স্ট্রোক `db.ann`-এ (পিডিএফ-পৃষ্ঠাভিত্তিক) থাকে। বোর্ডের স্ট্রোক কার্ডে (`lesson.board`)।
- **ক্যালকুলেটর:** ডান কিনারা থেকে ওভারলে (সাধারণ/সায়েন্টিফিক; DEG/RAD; 2nd = ইনভার্স ত্রিকোণমিতি; Ans)। "সরান ➜" বা 🖩 চাপলে ডানে চলে যায়; ক্লাস মোডে ডান পাশে 🖩 ট্যাব থাকে। পার্সার `eval` ব্যবহার করে না।
- **পিডিএফ-ফোল্ডার:** 📋 তালিকা → 📁 পিডিএফ ফোল্ডার → ফোল্ডার বাছুন (একবার)। সাবফোল্ডার ২ স্তর পর্যন্ত। অনুমতি স্থায়ী (persistable URI), কিন্তু ফোল্ডার সরালে/মুছলে আবার বাছতে হবে।

### ১৭.২ নতুন কোড
| ফাইল | কী |
|---|---|
| `PdfStore.kt` | `list(ctx)` (SAF ফোল্ডার থেকে PDF-তালিকা `[{n,id}]`), `render(ctx,name,page,width)` (`PdfRenderer`; JPEG ৮৮% data-URL; একসময় একটিই খোলা, `@Synchronized`), `reset`, `closeAll` |
| `Prefs.kt` | `pdfTree`/`setPdfTree` |
| `MainActivity.kt` | `REQ_TREE=4713`, `onActivityResult`-এ স্থায়ী-অনুমতি নিয়ে তালিকা পাঠানো (`pdfFolderDone`), `onDestroy`-এ `PdfStore.closeAll()`; ব্রিজ: `pickPdfFolder()`, `listPdfs()`, `pdfRender(id,name,page,width)` (পেছনের থ্রেডে আঁকে, `pdfDone(id,ok,data,n)` কল করে) |
| `index.html` | ক্লাস কার্ড (তালিকা/সম্পাদনা/ক্লাস মোড), `Pad` ক্লাস (আঁকা), ক্যালকুলেটর (`calcEval`), `syncNative`-এ `ann` ও `lessons` বাদ (নেটিভে ভারী ডেটা না পাঠাতে), আমদানিতে `cleanLesson`/`cleanStrokes`/`pdfOff` যাচাই |

### ১৭.৩ জানা সীমাবদ্ধতা
- পিডিএফ দেখা শুধু অ্যান্ড্রয়েড অ্যাপে (ব্রাউজারে পৃষ্ঠা আঁকা যায় না; কার্ড ও বোর্ড চলে)।
- পৃষ্ঠা ছবি হিসেবে আসে: টেক্সট সিলেক্ট/সার্চ নেই; জুম বাড়ালে পৃষ্ঠা আবার উচ্চ রেজুলুশনে আঁকা হয় (সর্বোচ্চ ১৫০০px চওড়া)।
- JSON ব্যাকআপে পিডিএফ ফাইল যায় না, শুধু রেফারেন্স ও মার্ক। মার্ক বেশি হলে `localStorage` (~৫ MB) ভরতে পারে; পৃষ্ঠাপ্রতি সর্বোচ্চ ৪০০ স্ট্রোক।
- "ছোট" মোড স্ক্রিনের নিচের অর্ধেক দখল করে; ওপরের অর্ধেকে অ্যাপের নিজের পাতা দেখা যায়, অন্য অ্যাপ নয় (অন্য অ্যাপ পাশে চাইলে Android-এর স্প্লিট-স্ক্রিন ব্যবহার করুন)।


## ১৮. উইজেট থেকে ক্লাস কার্ড ও ক্যালকুলেটর
> Kotlin/XML পরিবর্তনগুলো কম্পাইল ও ফোনে চালিয়ে দেখা হয়নি; JavaScript অংশ (`?lesson=` প্যারামিটার, `lessonIdx` সিঙ্ক, নেভ-বারের ক্যালকুলেটর) ব্রাউজারে পরীক্ষিত। `🖩` চিহ্ন কিছু ফোনে না-ও দেখা যেতে পারে বলে সব জায়গায় `🧮` করা হয়েছে।

### ১৮.১ আচরণ
- **📖 রেফারেন্স বোতাম (উইজেটের তালিকায়):** যে কাজের ক্লাস কার্ড আছে তার সারিতে সম্পাদনা ✎-এর পাশে বইয়ের আইকন আসে। যেকোনো সময় চাপলে অ্যাপ সরাসরি ক্লাস মোডে ওই কাজের কার্ড খোলে (প্রথম ধাপ ও তার প্রথম রেফারেন্সসহ)। একাধিক কার্ড থাকলে সর্বশেষ খোলাটি (`lessonLast`); না থাকলে কার্ডের তালিকা।
- **৫ মিনিট আগে থেকে হাইলাইট:** কাজ শুরুর ৫ মিনিট আগে থেকে শেষ সময় পর্যন্ত (শেষ সময় না থাকলে ১ ঘণ্টা) আইকন কমলা (`#E65100`), অন্য সময় ধূসর-নীল। মিনিটের টাইমারে নিজে বদলায়।
- **সারির বিন্যাস:** আইকন ৩০dp; তালিকা ≈ ৭০%, ডান কলাম ≈ ৩০% (weight ২.৪ : ১), ফলে নামের পরপরই বোতাম।
- **ডান কলাম (বড় বোতাম):** ওপরে ▲ ▼ 🧮; নিচে ＋ 📝 💰 (প্রতিটি ৩৪dp উচ্চতা, ১৮–২০sp); তার নিচে ক্ষুদ্র ফন্টে ↓আয় ↑খরচ = বাকি।
- **🧮 ক্যালকুলেটর:** `CalcActivity` — হোম-স্ক্রিনের ওপর ভাসমান ডায়ালগ (পর্দার ~৯৪% × ৭৮%, নিচে বসা), `assets/calc.html` লোড করে; সাধারণ ও সায়েন্টিফিক; বাইরে ট্যাপ বা ✕ বন্ধ চাপলে বন্ধ। পুরো অ্যাপ খোলে না। অ্যাপের ভেতরে নেভ-বারের 🧮 একই ক্যালকুলেটর ওভারলে হিসেবে দেখায়।

### ১৮.২ নতুন/বদলানো কোড
| ফাইল | কী |
|---|---|
| `CalcActivity.kt` | `Theme.Material.Dialog.NoActionBar`; WebView-এ `calc.html`; `CalcBridge.close()`; `setFinishOnTouchOutside(true)` |
| `assets/calc.html` | ক্যালকুলেটরের স্বতন্ত্র পাতা। **সতর্কতা:** `index.html`-এর ক্যালকুলেটর-কোডের (`const CALC` থেকে `calcKey` পর্যন্ত) অনুলিপি; একটি বদলালে অন্যটিও বদলাতে হবে |
| `Planner.kt` | `lessonIdx(ctx)` |
| `TaskListService.kt` | `lidx`, `nowH` (প্রতি `onDataSetChanged`-এ); কাজের সারিতে `item_ref` দেখানো ও `setColorFilter` দিয়ে রং; ক্লিক `op=lesson` |
| `TaskActionActivity.kt` | `op=lesson` → `MainActivity` (`lesson=<jobId>`) |
| `MainActivity.kt` | `lesson` extra → URL `&lesson=` |
| `TaskWidgetProvider.kt` | `tw_calc` PendingIntent (request-code `2200+id`) |
| `layout/task_item.xml` | `item_ref` ইমেজ; আইকন ৩০dp |
| `layout/task_widget.xml` | ডান কলাম ৩+৩ বোতাম, weight ২.৪:১, `minHeight` ৯২dp |
| `drawable/ic_book.xml` | বইয়ের আইকন |
| `AndroidManifest.xml` | `CalcActivity` ঘোষণা |
| `index.html` | `lessonIdx()` সিঙ্ক; `?lesson=`; `db.lessonLast`; নেভ-বারে 🧮 |


## ১৯. গ্রাফের লেখা পরিষ্কার করা
> উইজেটের Kotlin অংশ কম্পাইল করে বা ফোনে দেখা হয়নি; অ্যাপের অংশ ব্রাউজারে পরীক্ষিত।

- **উইজেটের সময়রেখা (`WidgetRenderer.render`) — সংশোধিত:** নামাজের লেবেল এখন ৯০° ঘোরানো (খাড়া) লেখা, প্রতিটি রেখার বাঁ পাশে (একেবারে বাঁ কিনারায় হলে ডানে), নিচ থেকে ওপরে পড়ার দিকে: `ফজর ৫:২০ AM`। আসর (শাফিঈ/হানাফী) সংক্ষেপে `আসর শা`/`আসর হা`। লেখা শুধু নিজের রেখার গায়ে থাকে (রেখাগুলো আগে আঁকা, লেখায় সাদা হ্যালো), তাই একটির ওপর আরেকটি চাপার সুযোগ নেই; জায়গা (≈ রেখার ওপরের অংশ) কম হলে ফন্ট ১১.৫ থেকে সর্বনিম্ন ৮.৫ পর্যন্ত ছোট হয়। আগের ওপর-নিচ স্তরবিন্যাস বাদ। এছাড়া কাজের বারে একই সারিতে বার চাপাচাপি করলে (৩ সারির বেশি একসঙ্গে) পরের বারের লেখা বাদ যায়, ফলে বারের লেখা একটির ওপর আরেকটি আঁকা হয় না।
- **অ্যাপের দিন-গ্রাফ (`dayInner`):** বারের পাশের লেখা এখন শুধু ছোট নাম (সময় ও ট্যাগ বাদ; সেগুলো বারে ধরলে টুলটিপে)। বার যথেষ্ট চওড়া হলে নাম বারের ভেতরে সাদা অক্ষরে; না হলে একই সারির পরের বারের আগে জায়গা থাকলে পাশে (দরকারে `…` দিয়ে ছেঁটে), তা না থাকলে বাঁ পাশে, নইলে বাদ। ফলে এক লেখা আরেকটির ওপর চাপে না।
- **গ্রাফের নিচের লেজেন্ড:** (ক) `#plegend` — রেখার নাম এখন ৩ কলামের গ্রিডে `● নাম`, কোনো সময় নেই। (খ) `#tasklegend` — সেদিনের কাজগুলো সময়ক্রমে, ৩ কলামের গ্রিডে `● ছোট নাম` (সময় ও ট্যাগ নেই), বাম থেকে ডানে পরপর, নাম বড় হলে `…`।
- **বাকি:** সপ্তাহ/মাস গ্রাফের ঘোরানো (ভার্টিকাল) লেখা অপরিবর্তিত; PNG/প্রিন্টে কাজের তালিকায় সময় এখনো আছে।


## ২০. উইজেটের নতুন তালিকা-বিন্যাস, ঋণসহ আয়-খরচ
> Kotlin/XML পরিবর্তন কম্পাইল ও ফোনে চালিয়ে দেখা হয়নি; JavaScript অংশ ব্রাউজারে পরীক্ষিত। বিন্যাসের ডেমো ছবি (`widget_demo.png`) ব্যবহারকারী অনুমোদন করেছেন।

### ২০.১ তালিকার সারি (`task_item.xml`, `TaskListService`)
- বাঁ ৬০% (`weight 6`): নাম ও সময় (ছোট কাজে ইনডেন্ট `item_indent`; মূল কাজে ▾/▸ `item_arrow`)। ডান ৪০% (`weight 4`): বাম থেকে পরপর পাঁচটি সমান ঘর `s1..s5` (ফাঁকা ঘর `INVISIBLE`, তাই জায়গা ধরা থাকে — ✎ সব সারিতে একই কলামে)।
- **নামাজ:** পাঁচটি বাটন সরাসরি: ✓✓ মসজিদে (`m`), ✓ জামাত (`g`), লাল ✓ একাকি (`s`), সবুজ ✗ কাজা (`q`), লাল ✗ পড়া হয়নি (`x`)। নোট বা ডকুমেন্ট নেই। নামে চেপে ৫-আইকন মোডে ঢোকার ধাপ বাদ।
- **অন্য কাজ:** ১ ✎ সম্পাদনা, ২ ডকুমেন্ট (শুধু কাজে ক্লাস কার্ড থাকলে; শুরুর ৫ মিনিট আগে থেকে কমলা), ৩ ফাঁকা, ৪ ✗ (মূল কাজে অনুপস্থিত / ছোট কাজে অফ গেছে), ৫ ✓ (শেষ / উপস্থিত / হয়েছে)। ছোট কাজে ✗ ✓ শুধু মূল কাজ উপস্থিত হলে।
- **মূল কাজ ▾/▸:** চাপলে (`op=toggle`, `Prefs.setExp("কাজের id@তারিখ", ১/০)`) ভেতরের ছোট কাজ সারিতে দেখায়/লুকায়। ডিফল্ট: মূল কাজ উপস্থিত (`done`) হলে খোলা, নইলে বন্ধ। অনুপস্থিত (`skip`) হলে মূল ও ছোট কাজ কোনোটিই দেখায় না। মূল কাজ উপস্থিত হওয়ার পরও সারিতে থাকে (নামের শেষে ✓)।
- **নমনীয় নোট:** ◆, "সময় নেই · ২/৩ বার · ১০/৩০ মি"; ১ ✎ (ছোট-নোট ফর্ম), ৩ ঘড়ি, ৫ ✓ একবার শেষ। ঘড়ি চাপলে (`note_open`, ৯০ সেকেন্ড) সারিটি মিনিট-বাছাই সারিতে (`note_minutes.xml`: ৫, ১০, ১৫, ৩০, ✕) বদলায়; মিনিট চাপলে `Planner.noteAddMinutes` জমা (মোট পূর্ণ হলে `done`ও) এবং অপেক্ষমাণ তালিকায় `n:id|পিরিয়ড|সময়` = `pN` যায়।
- নতুন আইকন: `ic_doc.xml`, `ic_clock.xml`। `pray_choose.xml` ও `Prefs.prayOpen` আর ব্যবহৃত নয় (নিরাপদে মোছা যায়)।

### ২০.২ ডান কলাম (`task_widget.xml`)
```
▲   📝   🧮
＋  💰   = ৳হাতে
▼   ↓৳আসলো ↑৳গেল
```
প্রতিটি সারি ৩৪dp; ▲ ▼ ＋-এর ওপরে-নিচে (একই কলামে)। নিট শুধু অঙ্ক (`= ৳৩,৭৫০`, কালো)। ↓ আসলো, ↑ গেল = চলতি মাস; `=` হাতে আছে = সব সময়ের মোট।

### ২০.৩ ঋণসহ আয়-খরচ
- ধরন (`type`): খরচ, আয়, ঋণ নিলাম, ঋণ দিলাম, ঋণ পরিশোধ করলাম, ঋণের টাকা ফেরত পেলাম। ঋণের ধরনে খাতের বদলে "কার সঙ্গে" (নাম; আগের নামের ড্যাটালিস্ট)।
- **হাতে আসা** = আয় + ঋণ নিলাম + ফেরত পেলাম; **হাত থেকে যাওয়া** = খরচ + ঋণ দিলাম + পরিশোধ করলাম; **হাতে আছে** = সব সময়ের (আসা − যাওয়া)। উইজেটে শুধু এই তিনটি অঙ্ক (`Planner.fin`)।
- অ্যাপের ভেতরে অতিরিক্ত: এই মাসের আয়/খরচ/ঋণ নেওয়া/দেওয়া/পরিশোধ/ফেরত আলাদা; ঋণের মোট "আমার দেনা" ও "আমার পাওনা" এবং ব্যক্তিভিত্তিক বাকি (`নেওয়া − পরিশোধ`, `দেওয়া − ফেরত`); আয়-খরচের খাতভিত্তিক যোগফল (ঋণ বাদে)।
- আমদানিতে `type` ছয়টির বাইরে হলে খরচ ধরা হয়।


## ২১. ক্লাস মোডের জায়গা বাঁচানো, দুই-প্যান ভাগ ও উইজেটের শীর্ষ-লেখা
> Kotlin/XML পরিবর্তন কম্পাইল ও ফোনে চালিয়ে দেখা হয়নি; ক্লাস মোড ব্রাউজারে নকল ব্রিজ দিয়ে পরীক্ষিত (৩৬০×৭৪০ পর্দায় শীর্ষ ২৪px + নিচের বার ১০৩px, মাঝের নথি-জায়গা ≈ ৮৩%)।

### ২১.১ ক্লাস মোডের নতুন বিন্যাস
- **শীর্ষ এক লাইন (২৪px):** কার্ডের নাম ও শ্রেণি, ধাপ-তথ্য (`ধাপ ১/৭ · পূর্বজ্ঞান যাচাই · ৫ মি · রেফ ১/২`) এবং সরু ✕ (কম উচ্চতা, বেশি চওড়া)। আলাদা শিরোনাম-বার, তিন ট্যাব-বোতাম, পিডিএফের লম্বা নাম ও রেফারেন্স-চিপের সারি বাদ।
- **নিচের তিন সারির বার:** (১) টুল: 👆 ✎ 🖍 ⌫ রং ↶ 🗑 ＋ － জুম-% (২) 📄 (পাশে পৃষ্ঠা-সংখ্যা), রেফারেন্স-নম্বর বাটন `১ ২ …` (ধাপের রেফারেন্স; হোভারে নাম ও পৃষ্ঠা), 📖 ☰ ▢ (প্যানের ধরন: বই / ধাপ-লাইন / বোর্ড), ⫶⫶ (দুই ভাগ) (৩) `◀◀ ◀ ▭ ▶ ▶▶ 🧮` ছোট বাটন।
- **📄 বাটন:** চাপলে ডায়ালগ — পিডিএফের পুরো নাম ও পৃষ্ঠা/মোট, পৃষ্ঠায় যান (বইয়ের ছাপা নম্বর), ⇄ নম্বর মেলান, অন্য পিডিএফ বাছা, এবং এই কার্ডের সব ধাপের সব রেফারেন্স (চাপলে সেখানে লাফ)।
- **দুই ভাগ (⫶⫶):** মাঝের জায়গা ওপর-নিচ দুই প্যানে ভাগ হয় (চওড়া পর্দায় পাশাপাশি)। প্রতিটি প্যান আলাদাভাবে পিডিএফ (নিজস্ব ফাইল, পৃষ্ঠা, জুম, মার্ক), ধাপ-লাইন বা হোয়াইটবোর্ড হতে পারে — যেমন ওপরে বই, নিচে বোর্ড, বা দুটি আলাদা বই। প্যানে ছুঁলে সেটি সক্রিয় (নীল বর্ডার); ◀ ▶ পৃষ্ঠা, জুম, টুল, 📖/☰/▢ ও `◀◀ ▶▶`-এর রেফারেন্স সক্রিয় (পিডিএফ) প্যানে কাজ করে। ভাগ চালু করলে কার্ডের দ্বিতীয় রেফারেন্স থাকলে নিচের প্যানে সেটি খোলে, নইলে বোর্ড।
- 🧮 ফ্লোটিং ট্যাব ক্লাস মোডে দেখানো হয় না (নিচের 🧮 আছে)।

### ২১.২ উইজেটের শীর্ষ
- পরবর্তী কাজ: `কাজ: ১৪:৩০ হিরা মন..` — ছোট নাম (না থাকলে শিরোনাম) থেকে ৭ অক্ষর-গুচ্ছ (`BreakIterator`; যুক্তাক্ষর ভাঙে না) ও শেষে `..` (`WidgetRenderer.clip`)। `Planner.Job`-এ `short` ক্ষেত্র যোগ।
- পরবর্তী নামাজ: `আসর হা`/`আসর শা`। ঘড়ি ৩০sp, `singleLine`, ডান লেখার `maxWidth` ১২৪dp — ফলে ঘড়ি আর বাঁয়ে চাপা পড়ে না ও "pm" নিচে ভাঙে না।


## ২২. মূল কাজের উপস্থিতি ও ছোট কাজ (একাধিক সময়ের মূল কাজসহ), রুটিন-টেবিলের স্বয়ংক্রিয় অবস্থা
> Kotlin অংশ কম্পাইল ও ফোনে চালিয়ে দেখা হয়নি; JavaScript অংশ ব্রাউজারে একাধিক-সময়ের মূল কাজ বানিয়ে পরীক্ষিত।

### ২২.১  সমস্যা ও সমাধান
- **কারণ:** মূল কাজের একাধিক সময় (`slots`) থাকলে প্রতিটি সময়ের আলাদা অবস্থা-চাবি (`id`, `id~1`…)। উইজেটের তালিকা মূল কাজকে শুধু `job.id` ধরে খুঁজত, ফলে শেষ সময়ের (যেটায় উপস্থিতি দেওয়া হয়নি) অবস্থা পড়ে ছোট কাজগুলো লুকিয়ে যেত। অ্যাপ (`parOf`) আবার সবসময় প্রথম সময়ের অবস্থা দেখত।
- **নিয়ম এখন:** ছোট কাজের মূল = সেই কাজের শুরুর সময়ের আগের সবচেয়ে কাছের মূল-কাজ-স্লট (`TaskRows.parentItem`, JS `parOf`)। উপস্থিতি একবার (ওই স্লটে); মূল কাজে ✓ দিলে ওই স্লটের ছোট কাজগুলো উইজেটে সামনে আসে এবং **প্রতিটি নিজে "হয়েছে/অফ গেছে" না হওয়া পর্যন্ত** থাকে (ডকুমেন্ট-বাটনসহ)। মূল কাজে ✓ চাপলে আগে হাতে-বন্ধ করা ▸ অবস্থাও মুছে ▾ খোলা হয় (`Prefs.setExp(…,1)`)। ▾/▸ এর খোলা-বন্ধ অবস্থা এখন স্লট (`sid`) ধরে।
- অ্যাপে মূল কাজের স্লট-কার্ডে শুধু ওই স্লটের ছোট কাজ দেখায় (`subsOf`)।

### ২২.২ রুটিন-টেবিল (সাপ্তাহিক সারাংশ)
- ঘরের অবস্থা কাজের তালিকা, উইজেট ও উপস্থিতি-মেনু থেকে আপনা থেকে আসে (নামাজ-টেবিলের মতো); `agg` একদিনের সব স্লট মিলিয়ে ✓ / ✗ / `১/২` (কিছু সময়ের কাজ হয়েছে) / ○ দেখায়।
- একাধিক-সময়ের কাজের ঘর শুধু দেখায় (চাপলে বদলায় না); এক-সময়ের ঘর আগের মতো চাপলে বদলায়। ছোট কাজের ঘর "আগে মূল কাজে উপস্থিত চিহ্ন দিন" তালায় থাকে যতক্ষণ তার মূল-স্লটে উপস্থিতি নেই।
- মূল কাজের "উপস্থিত/অনুপস্থিত/ছুটি/কর্মদিবস" গণনাও `agg` ধরে।


## ২৩. তালিকায় সংক্ষিপ্ত নাম, ফোন থেকে আপলোড
- উইজেটের তালিকার সারিতে কাজের **সংক্ষিপ্ত নাম** (`Job.short`; না থাকলে শিরোনাম) + দিনের ট্যাগ; অক্ষর ১২.৫sp। (শীর্ষের "পরবর্তী কাজ" ৭ অক্ষর + `..` আগের মতো; অ্যাপে গ্রাফের নিচের তালিকা আগে থেকেই সংক্ষিপ্ত নামে।)
- `build-apk.yml` হালনাগাদ: রিপোজিটরির মূলে `.zip` থাকলে `_src`-এ খুলে ভেতরের `settings.gradle.kts`-এর ফোল্ডারে বিল্ড; না থাকলে আগের মতো রিপোজিটরির ভেতরে প্রকল্প খুঁজে বিল্ড। ফলে ফোন থেকে শুধু একটি জিপ আপলোড করলেই চলে (বিস্তারিত `BUILD.md`)।


## ২৪. রিমাইন্ডার: শব্দ-ভাইব্রেশন ঠিক করা, শুরুর সতর্কতা, নামাজের ৫ বোতাম ও আযানের অডিও
> Kotlin/XML কম্পাইল ও ফোনে চালিয়ে দেখা হয়নি। জাভাস্ক্রিপ্ট সেটিং অংশ (ডিফল্ট ও পুরনো সেটিং মাইগ্রেশন) ব্রাউজারে পরীক্ষিত।

### ২৪.১ আগের সমস্যা (কোড দেখে)
- ডিফল্ট "কত আগে" ছিল ০ (ঠিক সময়ে), ৩০ নয়।
- নোটিফিকেশন-চ্যানেল (`tasks_n`, `tasks_a`, `prayer`) একবার তৈরি হলে অ্যাপ তার শব্দ/ভাইব্রেশন পরে বদলাতে পারে না; ফোনে সেটি Silent হয়ে থাকলে নতুন বিল্ডেও নিঃশব্দ থাকে।
- ওয়াক্ত শেষের রিমাইন্ডার শুধু ৩০ মিনিট আগে (ওয়াক্ত ≥ ১.৫ ঘণ্টা হলে)।
- স্ক্রিন জ্বালানোর ব্যবস্থা শুধু "অ্যালার্ম" ধরনের কাজে (ফুল-স্ক্রিন) ছিল।

### ২৪.২ এখন
- **নতুন চ্যানেল (নাম `…2`):** `tasks_n2` (আগাম), `start2` (শুরুর সতর্কতা), `tasks_a2` (অ্যালার্ম), `pray_start2[a]`, `pray_end2[s]`। পুরনো তিনটি মুছে ফেলা হয়। সাধারণ চ্যানেলের শব্দ `USAGE_NOTIFICATION` — ফোনের সাউন্ড/ভাইব্রেট/সাইলেন্ট মোড মেনে চলে; ভাইব্রেশন চালু। অ্যালার্ম চ্যানেল `USAGE_ALARM`।
- **কাজ:** (ক) `lead` মিনিট আগে সাধারণ নোটিফিকেশন (✓ শেষ / ✗ বাদ / ⏰ স্নুজ; ডিফল্ট ৩০; পুরনো `lead=0` সেটিং একবার ৩০-এ উঠে) (খ) `warn` মিনিট আগে (ডিফল্ট ২; ০/১/২/৩/৫) শুরুর সতর্কতা — `ধরন` সেটিং (সাধারণ/অ্যালার্ম) এটিতে প্রযোজ্য; স্ক্রিন জ্বলে (`WAKE_LOCK`, ৮ সেকেন্ড, `ACQUIRE_CAUSES_WAKEUP`) এবং লকস্ক্রিনে নোটিফিকেশন দেখা যায়। `lead=0` ও `warn=0` হলে ঠিক সময়ে একটি।
- **নামাজ:** ওয়াক্ত শুরুতে (`p`) স্ক্রিন জ্বলে ও আযানের অংশ বাজে; শেষের ৩০ মিনিট আগে (`pe`, ওয়াক্ত ≥ ১.৫ ঘণ্টা) ও ১০ মিনিট আগে (`pf`, ওয়াক্ত ≥ ০.৫ ঘণ্টা) "সালাত, সালাত" শিরোনামে রিমাইন্ডার। নোটিফিকেশনের ছোট ও বড় উভয় রূপে ৫ বোতাম (`notif_pray.xml`): ✓✓ মসজিদে, ✓ জামাত, লাল ✓ একাকি, ✗ কাজা, লাল ✗ হয়নি — ছোট ও বড় রূপেই একই; চাপলে উইজেট ও অ্যাপে অবস্থা বসে।
- সেটিংসে নতুন ঘর "শুরুর আগে স্ক্রিন-জাগানো সতর্কতা"; আমদানি-রপ্তানিতে `warn`/`v2` আছে।

### ২৪.৩ আযান ও "সালাত, সালাত" অডিও
**(হালনাগাদ: ফাইল দুটি এখন জিপেই আছে — §৩২)।** নিচের নামে ফাইল রাখলে চ্যানেল নিজে সেটি ব্যবহার করে; না থাকলে ফোনের সাধারণ নোটিফিকেশন-শব্দ:
- `app/src/main/res/raw/azan_hayya.mp3` — "হাইয়া আলাস সালাহ" ×২ ও "হাইয়া আলাল ফালাহ" অংশ (ছোট ক্লিপ, সর্বোচ্চ ১০–২০ সেকেন্ড)
- `app/src/main/res/raw/salat_salat.mp3` — "সালাত, সালাত"
নাম ছোট হাতের ইংরেজি অক্ষর/সংখ্যা/`_`, কোনো স্পেস নয়; `.ogg`/`.wav`-ও চলে। ফাইল যোগ হলে চ্যানেলের নামে `a`/`s` যুক্ত হয়ে নতুন চ্যানেল বানায় (ফলে বদলানো শব্দ কাজ করে)।
গিটহাব ওয়েবে: Add file → Create new file → নামের ঘরে `app/src/main/res/raw/.gitkeep` লিখে Commit; তারপর ওই ফোল্ডারে ঢুকে Add file → Upload files দিয়ে mp3 ফাইল দিন।

## ২৫. উইজেট থেকে শেষ মূল কাজ সরানো
মূল কাজে উপস্থিতি দেওয়ার পর ওই সময়ের কোনো অমীমাংসিত ছোট কাজ না থাকলে মূল কাজটি উইজেটের তালিকা থেকে সরে যায়। উপস্থিতি ও ক্লাসের রেকর্ড অক্ষত থাকে।

## ২৬. ক্লাস মোড হারিয়ে না যাওয়া
ফোন কল, মিনিমাইজ বা অ্যাপ নতুন করে লোড হলেও ক্লাস মোড আগের অবস্থায় ফিরে আসে: কার্ড, ধাপ, রেফারেন্স, দুই ভাগ চালু কি না, কোন প্যান সক্রিয়, প্রতিটি প্যানের ধরন (পিডিএফ/ধাপ/বোর্ড), ফাইল, পৃষ্ঠা ও জুম, টুল, ছোট/বড় আকার। অবস্থা `localStorage["planner-cls-view"]`-এ প্রতি ১.৫ সেকেন্ডে (বদলালে), অ্যাপ লুকালে ও `pagehide`-এ লেখা হয়; ২৪ ঘণ্টার বেশি পুরনো হলে বা ✕ দিয়ে বন্ধ করলে মুছে যায়। উইজেটের 📖 থেকে নির্দিষ্ট কার্ডে ঢুকলে সেটিই আগে খোলে। কলম/বোর্ডের আঁকা আগের মতো `db`-তে আলাদাভাবে সংরক্ষিত।


## ২৭. তারিখযুক্ত ক্লাস কার্ড ও কার্ড-ছক (CSV) এক্সপোর্ট/ইম্পোর্ট
> JavaScript অংশ ব্রাউজারে পরীক্ষিত (এক্সপোর্ট-ক্রম, বাংলা অঙ্ক, পৃষ্ঠা-পরিসর, পুনঃইম্পোর্টে হালনাগাদ, তারিখ ধরে কার্ড খোলা); Kotlin অংশ কম্পাইল/ফোনে চালানো হয়নি।

### ২৭.১ ডেটা
কার্ডে নতুন ক্ষেত্র: `date` (ISO তারিখ, ফাঁকা = তারিখহীন পুরনো কার্ড) ও `sk` (কাজের সময়-স্লটের পরিচয়: `id` বা `id~N`)। কার্ডের পরিচয় = `(job, date, sk)`। সম্পাদনা-ফর্মে কার্ড সংরক্ষণে `date`/`sk` অক্ষত থাকে। আমদানি-রপ্তানির `cleanLesson` এগুলো রাখে।

### ২৭.২ এক্সপোর্ট (📋 কার্ড → ⬇ ছক নামান)
- মূল কাজ বাছলে তার সব ক্লাস (ছোট কাজ), অন্য কাজ বাছলে ওই কাজ। কাজের `start` থেকে `until` পর্যন্ত (`until` না থাকলে শুরু/আজ থেকে ৯০ দিন; সর্বোচ্চ ৮০০ দিন)।
- **ক্লাস ধরে সাজানো:** একটি ক্লাসের সব তারিখ পরপর, তারপর পরের ক্লাস (মাঝে অন্য ক্লাস আসে না)। একই দিনে একই ক্লাসের দুটি সময়-স্লট থাকলে দুটি সারি। ছুটি/বাদ দিন বাদ।
- আগে থেকে কার্ড থাকলে তার ঘরগুলো আগে-ভরা আসে (ছক সম্পাদনা করে আবার ইম্পোর্ট করা যায়)।
- কলাম: `কী (বদলাবেন না)` | তারিখ | বার | মূল কাজ | ক্লাস | সময় | শিরোনাম | শ্রেণি | ইউনিট | পাঠ | সেশন | শিখনফল | উপকরণ | (প্রতি ধাপে দুটি: `ধাপ N লাইন`, `ধাপ N রেফারেন্স`) × ৮ | ধাপের মিনিট। ফাইল UTF-8 (BOM সহ) CSV, কমা-ভাগ।
- `কী` = `কাজের-id|স্লট|তারিখ` — ইম্পোর্টে এটিই কার্ড মেলায় (ক্লাসের নাম বদলালেও ঠিক থাকে)।

### ২৭.৩ ঘরে কী লেখা যায়
- লাইন ও শিখনফল: `;` দিয়ে ভাগ।
- রেফারেন্স: `ফাইল:পৃষ্ঠা; ফাইল:পৃষ্ঠা-পৃষ্ঠা`। ফাইলের নাম পুরো বা অংশ (পিডিএফ-ফোল্ডারের তালিকার সঙ্গে মেলে; একাধিক মিললে "অস্পষ্ট" ত্রুটি)। শুধু `৯০` লিখলে ওই ঘরের আগের ফাইল, নইলে ক্লাসের সবচেয়ে সাম্প্রতিক কার্ডের ফাইল ধরা হয়। পরিসর (`৮০-৮৩`) প্রতি পৃষ্ঠায় একটি রেফারেন্স (ধাপে সর্বোচ্চ ২০)। বাংলা/ইংরেজি অঙ্ক দুটোই চলে।
- মিনিট: `৩,৫,১৫,…` (খালি = বর্তমান/ডিফল্ট)।

### ২৭.৪ ইম্পোর্ট (📋 কার্ড → ⬆ ছক থেকে নিন)
ফাইল বাছা বা শিট থেকে কপি-পেস্ট (ট্যাব/কমা নিজে চেনে) → **যাচাই** (নতুন/হালনাগাদ/ফাঁকা/সমস্যার সারি-ভিত্তিক তালিকা; যেমন "পিডিএফ মেলেনি") → **বসান**।
- **কোনো ঘরে কিছু না থাকলে সারি বাদ** — ওই দিনের কার্ড তৈরি হয় না। অতীতের দিনে ডেটা দিলে কার্ড বসে, না দিলে ফাঁকা থাকে।
- বিদ্যমান কার্ডে শুধু **অ-খালি ঘর** বদলায়; লাইনে আগের টিক (✓) একই লেখার জন্য থাকে। ফাঁকা ঘর আগের মান রাখে। একই ছক বারবার ইম্পোর্ট করলে নকল কার্ড হয় না।
- শিরোনাম না দিলে `ক্লাসের নাম · তারিখ`। যে দিনে এখন ক্লাস নির্ধারিত নেই সেটি সতর্কতায় দেখায়, তবু বসে।

### ২৭.৫ কার্ড খোলা ও উইজেট
- কাজ/ক্লাসের 📋 বোতাম এবং উইজেটের ডকুমেন্ট-বোতাম: **ওই তারিখের** (স্লট মিলিয়ে) কার্ড সরাসরি খোলে; না থাকলে কার্ড-তালিকা। কার্ড-তালিকা তারিখ ধরে সাজানো, আজকেরটি সবুজ দাগে।
- উইজেটের ডকুমেন্ট-আইকন তখনই আসে যখন ওই কাজের আজকের তারিখের (বা তারিখহীন) কার্ড আছে (`lessonDates` সিঙ্ক; `Planner.lessonDates`, `TaskListService.hasCard`)।


## ২৮. কাজের ধরন, পিরিয়ড-তালিকা, কক্ষ, রুটিন-গ্রিড ও এক-লাইনের সারি
> জাভাস্ক্রিপ্ট ব্রাউজারে পরীক্ষিত (ধরন-বাছাই, গ্রিড-সম্পাদনা, ছোট কাজ তৈরি, ছক নামানো/বসানো, সারির উচ্চতা/ভাঙন); উইজেটে কক্ষ দেখানো হয় না।

### ২৮.১ কাজ যোগ: আগে ধরন
`＋` চাপলে (উইজেট থেকে যোগও) আগে বাছাই: **সাধারণ কাজ** বা **🏫 অফিস/মাদ্রাসা**। ফর্ম `#form[data-mode]` অনুযায়ী অপশন লুকায়:
- `simple`: মূল-কাজ-চেকবক্স, "কোন মূল কাজের অংশ", প্রক্সি নেই।
- `office`: ডিফল্ট সাপ্তাহিক (শনি–বৃহস্পতি), মূল কাজ চিহ্নিত, ছোট কাজ/প্রক্সি/ট্যাগ নেই; অতিরিক্ত বোতাম "🗓 সংরক্ষণ ও পিরিয়ড-রুটিন"।
- `sub`: মূল কাজ বাছার ঘর (ছোট কাজ সম্পাদনা/যোগ)।
গ্রাফে ট্যাপ বা ফাঁকা-সময়ের `＋` সরাসরি সাধারণ কাজের ফর্ম খোলে। আগের মূল কাজ সম্পাদনায় `office`, ছোট কাজে `sub`।

### ২৮.২ অফিস সেটআপ (🗓)
মূল কাজের সারিতে 🗓 বা উপরের বোতাম। ডায়ালগে:
1. **পিরিয়ড-তালিকা:** নাম + শুরু + শেষ, প্রতি পিরিয়ড এক লাইনে (ডিফল্ট ১ম–৬ষ্ঠ: ৯:০০–৯:৪০ … ১২:৩০–১:১০; ＋পিরিয়ড, ✕ মোছা)।
2. **কক্ষের তালিকা:** নাম/নম্বর (শিক্ষকের নাম নেই); চিপে ✕।
3. **রুটিন-গ্রিড:** সারি = পিরিয়ড (সময়সহ), কলাম = শনি রবি সোম মঙ্গল বুধ বৃহ। ঘরে চাপলে সম্পাদক: শ্রেণি, বিষয় (আগের নামের ড্যাটালিস্ট), কক্ষ (তালিকা থেকে), ঐচ্ছিক আলাদা সময় (ফাঁকা = পিরিয়ডের সময়), এবং "এই পিরিয়ডে আরও যেসব বারে একই" চেকবক্স। ঘরে ⏱ (আলাদা সময়), 📍 (কক্ষ) চিহ্ন।
4. **ছক (CSV):** ⬇ নামান / ⬆ বসান (ফাইল বা পেস্ট)। বিন্যাস: প্রথম কলাম পিরিয়ড, দ্বিতীয় সময়, তারপর বারের কলাম (বাংলা বা ইংরেজি নাম); ঘরের লেখা `৯ম ফিজিক্স @কক্ষ ২ ৯:০৫-৯:৪৫` (শ্রেণি = প্রথম শব্দ, বাকিটা বিষয়; `@` পরে কক্ষ; সময় ঐচ্ছিক)। বসানোর পর **সংরক্ষণ** চাপলেই প্রযোজ্য।

### ২৮.৩ সংরক্ষণে কী হয় (`applySched`)
- `db.sched[মূল-কাজ-id] = {per:[{k,n,a,b}], cells:{"k|বার": {cls,sub,room,a,b}}}`, `db.rooms = [..]`।
- **শ্রেণি + বিষয়** মিলে একটি ছোট কাজ (`gk` = `শ্রেণি|বিষয়`; শিরোনাম "৯ম · ফিজিক্স", ছোট নাম "৯ম ফিজিক্স")। একই (শুরু, শেষ, কক্ষ) এর বারগুলো একটি সময়-স্লট (`slots[].room` নতুন), ফলে একই বিষয়ের মঙ্গলের আলাদা সময় আলাদা স্লট। সাপ্তাহিক, শুরু/শেষ মূল কাজ থেকে।
- আগে তৈরি ছোট কাজ `gk` দিয়ে মিলিয়ে হালনাগাদ হয় (আইডি ও কার্ড অক্ষত)। গ্রিড থেকে বাদ পড়লে সেই ছোট কাজ **গতকাল পর্যন্ত** বন্ধ (`until`), মোছা হয় না।
- কক্ষ কাজের সারিতে `📍`, কার্ড-ছকে `কক্ষ` কলামে আসে।
- আমদানি-রপ্তানি: `rooms`, `sched`, জব-স্লটের `room`, জবের `gk` যাচাইসহ আছে।

### ২৮.৪ এক কাজ = এক লাইন (দৃশ্য)
দিনের কার্ড (`#agenda`) ৯০vw/৩৫০px; প্রতিটি কাজ/মূল কাজ/ছোট কাজ: `সময় | নাম (এক লাইন, বেশি হলে …) | ছোট বোতামের সারি` (flex, nowrap)। বোতাম আইকন (✎ সম্পাদনা, 📋 কার্ড, 🗓 রুটিন, ＋ ছোট কাজ); অবস্থা-মেনু ছোট (○ ✓ ✗, মূল কাজে ছু)। নামাজের সারিও এক লাইনে। মাউস/আঙুল ধরলে `title`/`aria-label` পুরো নাম বলে।

## ২৯. উইজেটের ঘড়ি ও আকার
- ঘড়িতে AM/PM নেই (`h:mm`) ও অক্ষর ৪০sp (বড় করলে সর্বোচ্চ ১.৪ গুণ); তারিখও একই অনুপাতে বাড়ে।
- ৫×৩ ডিফল্ট থাকে। উইজেট বড় করলে গ্রাফ সর্বোচ্চ প্রায় ৫৪% জায়গা পায়, বাকিটা (ন্যূনতম ১১২dp) নিচের কাজের তালিকা ও ডান কোণার বোতামের। তালিকার লেখা ও বোতামের উচ্চতা ১.০–১.৪ গুণ বাড়ে (বোতামের উচ্চতা Android ১২+-এ)।

## ৩০. পিরিয়ড অফিস-সময়ের ভেতরে (অটো ভাগ)
- রুটিন-সেটআপ খুললে (সংরক্ষিত না থাকলে) পিরিয়ডগুলো মূল কাজের **অফিস-সময়** (শুরু–শেষ) সমান ৬ ভাগে ভাগ হয়ে বসে — প্রথম ক্লাস অফিস শুরুর সময়েই। শেষ সময় না দেওয়া থাকলে প্রতি পিরিয়ড ৪০ মিনিট ধরা হয়।
- পিরিয়ড-তালিকার ওপরে: পিরিয়ড সংখ্যা, বিরতি (মিনিট) ও "কয় পিরিয়ড পর" বিরতি, আর **⚖ অফিস-সময় সমান ভাগ করুন** বোতাম (মিনিট সমান ভাগ; অবশিষ্ট মিনিট প্রথম পিরিয়ডগুলোতে ১ করে)। সংখ্যা বদলালেও ঘরের লেখা থাকে (ছাঁটা পিরিয়ডের ঘর বাদ)।
- হাতে কমবেশি: যেকোনো পিরিয়ডের শুরু/শেষ বদলানো যায়; "শেষ সময় বদলালে পরেরগুলোও সরুক" টিক থাকলে পরের সব পিরিয়ড সমান মিনিট সরে যায়।
- অফিস-সময়ের বাইরের পিরিয়ড লাল দাগে চিহ্নিত; সংরক্ষণে সতর্কবার্তা (তবু রাখা যায়)।

## ৩১. উইজেটের ঘড়ি (সেকেন্ডসহ), গ্রাফের লেখা, ডান কোণার আইকন
- ঘড়ি `h:mm` ৪৪sp ও পাশে ছোট (২০sp) লাল `:ss` সেকেন্ড (দুটি `TextClock`)। তারিখ ও ডানের লেখা সামান্য ছোট করে মাঝে বেশি জায়গা দেওয়া হয়েছে। বড় করলে ঘড়ি সর্বোচ্চ ১.৩ গুণ।
- গ্রাফে AM/PM নেই: নিচের ঘণ্টার অক্ষে শুধু সংখ্যা (৬ ৯ ১২ ৩ …), "এখন"-এর বক্সে শুধু ছোট সময় (যেমন ৩:৪৮)।
- ডান কোণার বোতাম: লেখা/আইকনের আকার উইজেটের উচ্চতা ও প্রস্থের ছোট অনুপাত (১.০–১.৪) ধরে বাড়ে; তিনটি সারি সমান ওজনে ছড়ায়, তাই শুধু উচ্চতা বাড়লে আইকন চওড়ায় উপচে না গিয়ে সারিগুলোর মাঝের ফাঁকা জায়গা বাড়ে।


## ৩২. নামাজের রিমাইন্ডার: আযান, ভলিউম-ধাপ, "জেনেছি" ও নোটিফিকেশন সেটিংস
> Kotlin/XML কম্পাইল ও ফোনে চালিয়ে দেখা হয়নি। জাভাস্ক্রিপ্ট সেটিংস-অংশ ব্রাউজারে পরীক্ষিত।

### ৩২.১ অডিও ফাইল (জিপে আছে)
- `app/src/main/res/raw/azan_hayya.mp3` (৩০ সেকেন্ড; আযানের অংশ) ও `salat_salat.mp3` (৮ সেকেন্ড; "আসসালাত, আসসালাত…" রিমাইন্ডার)।
- বাজায় `AudioService` (foreground service, `mediaPlayback`): `MediaPlayer`, `USAGE_NOTIFICATION`, `setVolume(v, v)` — ভলিউম = ফোনের নোটিফিকেশন-ভলিউমের শতাংশ। ফোন সাইলেন্ট/ভাইব্রেট মোডে শব্দ বাজে না (শুধু নোটিফিকেশনের ভাইব্রেশন); অ্যাপের "▶ শুনুন" বোতামে সাইলেন্টেও বাজে। পরের রিমাইন্ডার, "জেনেছি", নামাজের চিহ্ন, স্নুজ বা ✕ চাপলে অডিও থামে।
- নোটিফিকেশন-চ্যানেল `pray3` (ভাইব্রেশনসহ, নিঃশব্দ — শব্দ অ্যাপ নিজে বাজায়); অডিও ফাইল না থাকলে `pray3d` (ফোনের সাধারণ শব্দ)।

### ৩২.২ রিমাইন্ডারের নিয়ম (`Reminders.events`)
| কখন | ধরন (`kind`) | ভলিউম (ডিফল্ট) |
|---|---|---|
| ওয়াক্ত শুরু | `p` + আযান | ৩০% (`azanVol`) |
| ওয়াক্তকে `parts` (ডিফল্ট ৬) সমান ভাগ করে প্রতি ভাগের শেষে | `pm` + "আসসালাত" | ১৫% (`v0`), প্রতিবার +১০% (`vstep`), সর্বোচ্চ ৭০% (`vmax`) |
| ওয়াক্ত শেষের `finalMin` (৩০) মিনিট আগে | `pf` | `vmax` (৭০%) |
- **"✔ জেনেছি"** (নোটিফিকেশনের নিচে): ওই ওয়াক্তের মাঝের (`pm`) রিমাইন্ডার বাদ, শুধু শেষেরটি আসে (`Prefs.addAck`, ৩ দিন)। না চাপলে ভলিউম ধাপে ধাপে বাড়ে। শেষ রিমাইন্ডারের আগের ৫ মিনিটের মধ্যে পড়া মাঝের রিমাইন্ডার বাদ। নামাজের (৫টির যেকোনো) চিহ্ন দিলে সব বন্ধ।
- নোটিফিকেশনে ৫টি বোতাম + "জেনেছি" (শেষ রিমাইন্ডারে "জেনেছি" নেই)। স্ক্রিন জ্বলে।
- কাজের অ্যালার্ম ধরনে বাজার সময় `ringSec` (ডিফল্ট ৩০ সেকেন্ড; ১০–১২০)।

### ৩২.৩ সেটিংস (⚙ রিমাইন্ডার → 🔔 নোটিফিকেশন সেটিংস)
- ⚙ **ফোনের নোটিফিকেশন সেটিংস** (সিস্টেমের পাতা, ধরন ধরে শব্দ/ভাইব্রেশন/লাইট), আযান চালু/বন্ধ ও ভলিউম, মাঝের রিমাইন্ডার চালু/বন্ধ, ভাগ-সংখ্যা, প্রথম ভলিউম, প্রতিবার বাড়া, সর্বোচ্চ ভলিউম, শেষ রিমাইন্ডার কত মিনিট আগে, অ্যালার্ম কতক্ষণ বাজবে। "▶ শুনুন" বোতামে বেছে নেওয়া ভলিউমে শোনা যায়। সবই `db.rem`-এ (ব্যাকআপে যায়)।
- **↺ সব কাজকে ডিফল্টে:** সব কাজের আলাদা রিমাইন্ডার-ধরন মুছে সেটিংসের ডিফল্ট প্রযোজ্য। প্রতিটি কাজে আলাদা ধরন কাজের ফর্মের "রিমাইন্ডার" ঘরে (আগের মতো)।

## ৩৩. পরীক্ষা, ভাইব্রেট মোডে শব্দ, "এভাবে আসবে" সারাংশ
- **🧪 পরীক্ষা করে দেখুন** (🔔 নোটিফিকেশন সেটিংস-এর ভেতরে): ধরন বাছুন — নামাজ (ওয়াক্ত শুরু/আযান, মাঝের প্রথম বা শেষ ধাপের ভলিউম, শেষ রিমাইন্ডার), কাজ (আগাম, শুরুর সতর্কতা, অ্যালার্ম) — এবং কখন: এখনই / ১০ বা ৩০ সেকেন্ড পরে (আসল অ্যালার্ম দিয়ে; স্ক্রিন বন্ধ রেখে লকস্ক্রিন পরীক্ষা করা যায়)। `AndroidBridge.testKind` → `Reminders.testKind`।
- **ভাইব্রেট মোডে নামাজের শব্দ** (`silentVol`, ডিফল্ট ২৫%): ফোন সাধারণ মোডে — সেট করা ভলিউম (নোটিফিকেশন-স্ট্রিমে)। ভাইব্রেট মোডে — অ্যালার্ম-স্ট্রিমে (ওই মোডেও শোনা যায়) `ভলিউম × silentVol`; বিকল্প: বাজবে না / ১/৪ / ১/২ / পুরো। সাইলেন্ট মোডে কিছু বাজে না। (কাজের নোটিফিকেশনের শব্দ ফোন নিজের নিয়মে চালায়।)
- **"এভাবে আসবে" সারাংশ:** সেটিংস-ডায়ালগের মাথায় পরের ওয়াক্তের সময় ধরে সম্পূর্ণ সারি (শুরু, মাঝের রিমাইন্ডারগুলো ভলিউমসহ, শেষ রিমাইন্ডার) এবং কাজের নিয়ম লাইভ দেখায়; কিছু বদলালেই হালনাগাদ।

## ৩৪. নামাজের অবস্থা ও রিমাইন্ডার আলাদা
জেনেছি → মাঝের ধাপ বাদ; প্রথম তিনটি স্ট্যাটাস (`m`, `g`, `s`) → শেষ রিমাইন্ডার বাদ; নামের পাশে বন্ধ → ওই ওয়াক্তের সব পরবর্তী রিমাইন্ডার বন্ধ। এর বাইরে মাঝের ধাপ ও ভলিউম আগের নিয়মে।


## ৩৫. দুটি অ্যাপ, স্বয়ংক্রিয় বিল্ড ও অ্যাপ-আপডেট
> Kotlin/Gradle/Workflow অংশ কম্পাইল ও GitHub-এ চালিয়ে দেখা হয়নি; জাভাস্ক্রিপ্ট অংশ (শুধু-নামাজ মোড, আপডেট-সেটিংস) ব্রাউজারে পরীক্ষিত।

### ৩৫.১ দুটি অ্যাপ (Gradle `productFlavors`, dimension `edition`)
| | পূর্ণ (`full`) | শুধু নামাজ (`prayer`) |
|---|---|---|
| `applicationId` | `com.example.prayertimes` (অপরিবর্তিত → আগের অ্যাপের ওপর আপডেট) | `…prayertimes.namaz` (আলাদা অ্যাপ, ডেটা আলাদা) |
| APK | `planner.apk` | `prayer.apk` |
| নাম | নামাজ ও কাজ | নামাজ |
| কী থাকে | সব | নামাজের গ্রাফ/তালিকা/রিপোর্ট, নামাজের উইজেট, আযান ও রিমাইন্ডার, নামাজের নোটিফিকেশন-সেটিংস; **কাজ, কার্ড, রুটিন, হিসাব, কাজের উইজেট ও কাজের রিমাইন্ডার-অপশন নেই** |
`BuildConfig.PRAYER_ONLY` (Kotlin) এবং `?po=1` (পাতা) দিয়ে ভেদ। `app/src/prayer/` ফোল্ডারে কাজের উইজেট-রিসিভার `tools:node="remove"` ও আলাদা নাম/বিবরণ। পাতায় `PO` হলে `jobs()` খালি, কাজের বোতাম/অংশ (`#plus #qn #qc #qk #quickArea #routine #autoFin…` ও `.todo`) লুকানো। `Reminders.events` কাজ বাদ দেয়।

### ৩৫.২ স্বয়ংক্রিয় workflow (`.github/workflows/build-apk.yml`)
- ট্রিগার: `main`/`master`-এ পুশ (`.md`/`docs` বাদে) বা হাতে চালানো; আগের চলমান রান বাতিল (`concurrency`)।
- ধাপ: প্রকল্প-ফোল্ডার খোঁজা (রিপোজিটরির মূলে `.zip` থাকলে খুলে) → `gradle assembleFullDebug assemblePrayerDebug` → `planner.apk`, `prayer.apk` নামকরণ → আর্টিফ্যাক্ট → Release `build-<run_number>` (উভয় APK, `make_latest`)। `versionCode = ১০০ + run_number` দুই অ্যাপেই এক।

### ৩৫.৩ অ্যাপের ভেতরে আপডেট (`Updater`, `UpdateJobService`, `UpdateActivity`, `InstallResultReceiver`)
- উৎস: `https://api.github.com/repos/Masum-developer-python/ToDo/releases/latest`; ট্যাগ `build-N` → কোড `১০০+N`; নিজের অ্যাপের নামের ফাইল (`planner.apk`/`prayer.apk`)।
- কখন চেক: অ্যাপ খুললে (৬ ঘণ্টার বেশি আগে চেক হলে) এবং `JobScheduler`-এ প্রতি ১২ ঘণ্টায় (ইন্টারনেট থাকলে)।
- মোড (সেটিংস → 🔄 অ্যাপ আপডেট): **বন্ধ / জানাবে (ডিফল্ট) / নিজে নামাবে**। "জানাবে": নোটিফিকেশনে "⬇ আপডেট" → চাপলে নামিয়ে `PackageInstaller` সেশনে ইনস্টল। "নিজে নামাবে": অনুমতি থাকলে নিজে নামিয়ে ইনস্টল চেষ্টা (Android ১২+ এ `USER_ACTION_NOT_REQUIRED`; ফোন চাইলে নিশ্চিতকরণ নোটিফিকেশন)। প্রথমবার "অজানা অ্যাপ ইনস্টলের অনুমতি" দিতে হয়।
- "এখনই খুঁজুন" বোতাম; সংস্করণ-তথ্য দেখায়। দুই অ্যাপ নিজ নিজ APK-ই দেখে।

### ৩৫.৪ সাইনিং — গুরুত্বপূর্ণ নিরাপত্তা-সতর্কতা
`app/planner.p12` ও পাসওয়ার্ড (`planner123`) `build.gradle.kts`-এ আছে। রিপোজিটরি পাবলিক হলে এগুলো প্রকাশ্য — যে কেউ একই চাবিতে সই করা APK বানাতে পারে। এই চাবি বদলালে বর্তমান ফোনের অ্যাপের ওপর আপডেট বসবে না (সই না মিললে ইনস্টল হয় না)। তাই: (১) এখন ব্যাকআপ নিন; (২) পরে চাবিটি GitHub Secrets-এ রেখে ফাইল/পাসওয়ার্ড কোড থেকে সরান, অথবা (৩) নতুন চাবি বানিয়ে একবার মুছে নতুন ইনস্টল করুন। এটি এখনো করা হয়নি।

### ৩৫.৫ ক্র্যাশ-সংশোধন (সংস্করণ ৩.৩০)
`JobScheduler`-এ ইন্টারনেট-শর্ত দিলে `ACCESS_NETWORK_STATE` অনুমতি লাগে; না থাকায় অ্যাপ খোলার সময় `SecurityException` হতো। অনুমতি যোগ করা হয়েছে এবং আপডেট-শিডিউল এখন `try/catch`-এ, ফলে এই কারণে অ্যাপ আর বন্ধ হবে না।

### ৩৫.৬ দৈনিক আপডেট চেক
দুই অ্যাপেই আগের ১২ ঘণ্টার কাজ ও অ্যাপ খুললেই চেকের বদলে ফোনের স্থানীয় সময় সকাল ৬:৩০ থেকে দিনে একবার স্বয়ংক্রিয় চেক। নেটওয়ার্ক বা Android-এর ব্যাকগ্রাউন্ড নীতির কারণে দেরি হতে পারে। ম্যানুয়াল চেক আলাদা।

## ৩৬. নৈমিত্তিক কাজে ডকুমেন্ট ও নোট
> জাভাস্ক্রিপ্ট অংশ ব্রাউজারে পরীক্ষিত (মক পিডিএফ-ব্রিজ দিয়ে); আসল ফোনে পিডিএফ-রেন্ডার পরীক্ষা হয়নি।
- "নৈমিত্তিক কাজ" (ফিক্সড সময় ছাড়া) ফর্মে নতুন অংশ **📄 ডকুমেন্ট ও নোট (ঐচ্ছিক)**: ১টি ডকুমেন্টের ঘর (পিডিএফ + শুরুর পৃষ্ঠা), **＋ আরেকটি ডকুমেন্ট** দিয়ে সর্বোচ্চ ৪টি (যেমন: কুরআন + তাফসীর), এবং কয়েক লাইনের নোট (পিডিএফ ছাড়াও চলে)।
- কাজের কার্ডে নোটের প্রথম ৩ লাইন দেখায়; **📄 ডকুমেন্ট খুলুন** / **📝 নোট খুলুন**; **✎ ডকুমেন্ট/নোট** দিয়ে পরে বদলানো যায়।
- ডকুমেন্ট খুললে আগের ক্লাস-কার্ডের ভিউয়ারেই খোলে (জুম, কলম, হাইলাইট, বোর্ড): ২+ ডকুমেন্টে পর্দা ভাগ হয়ে প্রথমটি বামে/ওপরে ও দ্বিতীয়টি অন্যটিতে; তৃতীয়-চতুর্থটি রেফ-বোতামে। নোটের লাইনগুলো টিক-দেওয়া তালিকা হয়।
- বন্ধ করলে প্রতিটি ডকুমেন্টের শেষ দেখা পৃষ্ঠা মনে থাকে, পরেরবার সেখান থেকে শুরু।
- ভেতরে প্রতি কাজের জন্য একটি লুকানো কার্ড (`nd_<আইডি>`) থাকে; কাজ মুছলে সেটিও মোছে। ব্যাকআপ/রিস্টোরে `docs`, `memo` থাকে।

## শুধু নামাজ অ্যাপের দৈনিক সময়সূচি
দৈনিক কাজের কার্ডের বদলে ফজর শুরু থেকে এশা পর্যন্ত ছয়টি সময়ের তালিকা। পাশের দিনে যেতে অনুভূমিক স্ক্রল বা আগের/পরের দিনের বোতাম ব্যবহার করুন। পূর্ণ অ্যাপের কার্ড অপরিবর্তিত।

## সাপ্তাহিক অগ্রগতি টেবিল
পূর্ণ অ্যাপে বাম কলামের কাজের নাম চাপলে সেই কাজের সম্পাদনা ফর্ম খোলে। দিনের অবস্থার ঘরগুলোর আগের আচরণ অপরিবর্তিত।

## উইজেট: মূল কাজের তীর
দেখানোর মতো উপকাজ থাকলেই মূল সারিতে খোলা/বন্ধের তীর। প্রতিটি সারিতে একই তীরের কলাম; সাধারণ কাজ ও উপকাজে তীর নেই, অতিরিক্ত ইন্ডেন্ট নেই।

## নামাজের রিমাইন্ডারের অ্যালার্ম ভলিউম
দুই সংস্করণে নামাজের অডিও অ্যালার্ম চ্যানেলে বাজে। রিমাইন্ডারের সময় প্রয়োজনে অ্যালার্ম ভলিউম সাময়িক বাড়ে; সার্ভিস বন্ধ হলে আগের মাত্রা ফেরানোর চেষ্টা হয়, যদি চলার সময় মাত্রা বদলানো না হয়। রিং ও মিডিয়া ভলিউম অপরিবর্তিত। ভাইব্রেট মোডে সেট করা অনুপাত বহাল। Android-এর বাধা বা জোর করে অ্যাপ বন্ধ হলে শব্দ বা ভলিউম ফেরত নিশ্চিত নয়।

## রিমাইন্ডার ভলিউম
মাঝের নামাজ রিমাইন্ডারের নতুন ডিফল্ট ৫০%, ধাপে ১০ শতাংশ পয়েন্ট, সর্বোচ্চ ৭০%; সংরক্ষিত মান থাকলে তা বহাল। কাজের আগাম/শুরুর শব্দ ৬০%, অ্যালার্ম ৭৫%; পৃথক অ্যালার্ম স্ট্রিমে, মূল ভলিউম কম থাকলে সাময়িক বাড়ে। নতুন কাজের নোটিফিকেশন চ্যানেলে ভাইব্রেশন থাকে; শব্দ AudioService বাজায়।

নোটিফিকেশন-সেটিংসে ভলিউমের স্লাইডারের বদলে `−` / সংখ্যা-ঘর / `＋`। বোতামে ৫% করে কমে-বাড়ে; সংখ্যা লিখলে সরাসরি সেট হয় এবং সীমার মধ্যে আনা হয়।

## সর্বশেষ নামাজ রিমাইন্ডার নিয়ম
মসজিদে জামাত, কয়েকজনে জামাত বা একাকি চিহ্ন দিলে ওই নামাজ ও তারিখের সব রিমাইন্ডার বাদ। সময়সূচি তৈরি এবং প্রদর্শনের ঠিক আগে দুবার যাচাই হয়। জেনেছি শুধু মাঝেরগুলো বন্ধ করে; শেষটি তখনও প্রযোজ্য যদি নামাজ পড়া চিহ্নিত না হয়। বন্ধ সব পরবর্তী রিমাইন্ডার বাদ দেয়। নোটিফিকেশনের শিরোনাম ও ফাঁক ছোট করে স্ট্যাটাস বোতাম ওপরে আনা হয়েছে।

নামাজের নোটিফিকেশনে নামের পাশের "বন্ধ" লেখার বদলে লাল বৃত্তে ✕ বোতাম; কাজ আগের মতোই ওই ওয়াক্তের সব পরবর্তী রিমাইন্ডার বন্ধ করে।

## ভাসমান রিমাইন্ডার পপআপ
পর্দার নিচের দিকে মাঝ বরাবর গোল পপআপ: মাঝে ছোট বার্তা, চারপাশে বোতাম (নামাজে ৫ স্ট্যাটাস, জেনেছি, ✕ বন্ধ; কাজে শেষ/বাদ/স্নুজ/পরে)। নোটিফিকেশন বারে শুধু লেখা। "অন্য অ্যাপের ওপর দেখানো" অনুমতি ও সেটিংসের সুইচ চালু থাকলে কাজ করে; না থাকলে আগের নোটিফিকেশন-বোতাম। Android-এর ব্যাকগ্রাউন্ড নীতিতে সরাসরি খুলতে না পারলে নোটিফিকেশন চাপলে/লক-স্ক্রিনে পপআপ খোলে।

## ক্লাসের সময় ও ধাপের টাইমার
রিমাইন্ডার চালু এবং মূল কাজে উপস্থিত চিহ্ন থাকলে উপক্লাসের শুরুতে এবং শেষের ৫ মিনিট আগে সতর্কতা (শেষেরটি অ্যালার্ম স্কেলের ৫০%)। ৫ মিনিট বা ছোট ক্লাসে আলাদা শেষ সতর্কতা নেই। ক্লাস ডকুমেন্টে নির্ধারিত মিনিটের ধাপ খুললে শব্দহীন টাইমার ও অগ্রগতির রেখা চলে; ধাপ নিজে বদলায় না।

## এক দিনের সময় বদল
দৈনিক তালিকায় পুনরাবৃত্ত কাজের পেন্সিল চাপুন। ওই তারিখের নির্বাচিত সময়-স্লটের শুরু/শেষ বদলানো বা সাধারণ সময় ফিরিয়ে দেওয়া যায়। পুরো নিয়ম আলাদা বোতামে। `dayTimes` অ্যাপ, উইজেট ও রিমাইন্ডারের সময় গণনায় ব্যবহৃত হয় এবং JSON ব্যাকআপে থাকে।

## পপআপ ও ভলিউম (সর্বশেষ)
পপআপের বাইরে চাপলে সরে না; পিছনের বোতামে সরে নোটিফিকেশন বারে থাকে। নামাজের নোটিফিকেশনে "জেনেছি" (শেষ রিমাইন্ডার বাদে) ও "✕ বন্ধ" থাকে; কাজের নোটিফিকেশনে আগের বোতাম। শব্দ অ্যালার্ম-স্ট্রিমে; অ্যাপ প্রয়োজনে সাময়িক ভলিউম বাড়ায়, শেষে ফেরায়। নতুন ডিফল্ট: আযান ৪৫%, আসসালাত শুরু ৪৫%, সর্বোচ্চ ৬৫%। আগের সংরক্ষিত মানে একবার: আযান +১৫, আসসালাত শুরু/সর্বোচ্চ −৫ (আগের ডিফল্ট ১৫ হলে ৪৫)।

## লক স্ক্রিনে পপআপ
লক স্ক্রিনে সরাসরি পপআপ দেখাতে full-screen intent অনুমতি লাগে (Android 14+ এ সাধারণ অ্যাপে ডিফল্ট বন্ধ থাকতে পারে); "অন্য অ্যাপের ওপর দেখানো" অনুমতি থাকলে ব্যাকগ্রাউন্ড থেকেও খোলার চেষ্টা হয়। দুটির একটিও না থাকলে বোতামসহ সাধারণ নোটিফিকেশন। সেটিংসে অবস্থা ও অনুমতির বোতাম আছে; নির্মাতার (যেমন Xiaomi) আলাদা "লক স্ক্রিনে দেখান" অনুমতি অ্যাপের অনুমতি-পাতায় থাকে।

## নামাজের নোটিফিকেশন: এক সারি
বাম পাশে ছোট ওয়াক্তের নাম ও ভলিউম "(১৫%)"; একই সারিতে ৫টি স্ট্যাটাস বোতাম, জেনেছি ও লাল ✕। আগের দ্বিতীয় লাইন ও আলাদা জেনেছি-সারি নেই।

নামাজের নোটিফিকেশনের সারি: ওয়াক্তের নামের পরেই ব্র্যাকেটে ভলিউম (প্রথম লাইনে); ডানের শেষে ✕ বন্ধ এর পর ডান কোণে ✔ জেনেছি।

> নোট: নিচের নেভিগেশনওয়ালা নতুন UI (ধাপ ১–৩) বাতিল; গ্রাফই প্রধান পাতা। নতুন পরিকল্পনা PDF-এ।

## UI আপডেট (গ্রাফ প্রধান পাতা, কাঠামো অপরিবর্তিত)
- **টুলবার:** সবসময় দেখা যায় — দিন/মাস মোড, নৈমিত্তিক কাজ, আয়-খরচ, ক্লাস কার্ড, ⋯, ＋। বাকি (ব্যাকআপ নামান/লোড, ছবি, গ্রাফ/সাপ্তাহিক প্রিন্ট, বছরের ফিতা, ক্যালকুলেটর) **⋯** মেনুতে; বোতামগুলোর আইডি ও কাজ একই।
- **কাজ যোগ/সম্পাদনা ফর্ম:** নাম → পুনরাবৃত্তি (বোতাম; পুরনো বাছাই-তালিকা লুকানো কিন্তু একই মান) → তারিখ/বার → শুরু/শেষ → সময়-সরান। **আরও অপশন** (ছোট নাম, রং, ক্যাটাগরি, রিমাইন্ডার, ট্যাগ) ও **মূল কাজ / প্রক্সি** ভাঁজে। নিচে স্থির সংরক্ষণ-সারি; সব পুরনো ফিল্ড আছে।
- **নৈমিত্তিক কাজ:** মিনিট/কতবার একই সারিতে, "কখন দেখাবে" বোতামে। **আয়-খরচ:** ধরন বোতামে, টাকা বড় ঘরে।
- **নোটিফিকেশন সেটিংস:** ওপরে এক-নজর সারাংশ; ভাগ (পপআপ, নামাজ, কাজ, ভাইব্রেট, পরীক্ষা) ভাঁজযোগ্য, প্রতিটিতে এক লাইনের অবস্থা।
- **সেটিংস:** অবস্থান, রিমাইন্ডার, অ্যাপ আপডেট, ছুটি — আলাদা ভাঁজ।
- রং-টোকেন (`--pri`, `--acc`…), কার্ড-শৈলী; মোবাইলে ডায়ালগ নিচ থেকে ওঠা শিটের মতো। গ্রাফ, কার্ড, উইজেট, রিমাইন্ডার-লজিক অপরিবর্তিত।
- নতুন ইনস্টলে ভলিউম ডিফল্ট ৪৫/৪৫/৬৫ থাকে; পুরনো সংরক্ষিত মানে একবারের সমন্বয় শুধু পুরনো ইনস্টলে।
- পরীক্ষা: `tests/smoke_test.py`।

- **পরের সংযোজন:** আয়-খরচের খাত বোতামে (চিপ); পর্যালোচনা ভাঁজযোগ্য কার্ড (এক লাইনের সারাংশসহ); সেটিংসের ভাঁজে এক লাইনের অবস্থা; শিরোনামের নিচে আজকের তারিখ; দিনের কার্ডে নতুন কোণ/সীমানা।

- **নৈমিত্তিক কাজ ও আয়-খরচ (আইকনিক):** ফিল্ডে আইকন + ছোট লেখা/প্লেসহোল্ডার (📝 ⏱ 🔁 📅 🏁 ৳ ✏️ 👤), "কখন দেখাবে" ও ধরন আইকন-বোতামে, বোতাম "✓ রাখুন"। নাম/মান একই; ডেটা অপরিবর্তিত। স্পেস অনুযায়ী ডায়ালগের ফর্ম-বোতামে ৪৪px স্পর্শক্ষেত্র ও reduced-motion। প্রধান পাতা গ্রাফই; নিচের নেভিগেশন নেই।

## পাতা-ভাগ (স্পেস অনুযায়ী, গ্রাফ ডিফল্ট)
অ্যাপ খুললে **📊 গ্রাফ** পাতা (টুলবার, ＋, ⋯, গ্রাফ, লেজেন্ড, বুকমার্ক)। ওপরের ট্যাব বা ডানে-বামে সোয়াইপে: **🗓 আজকের প্ল্যান** (দিনের কার্ড পুরো স্ক্রিনে; ডানে-বামে দিন বদল), **📋 পর্যালোচনা** (গণনা, নামাজের টেবিল, রুটিন), **🧰 আরও** (নৈমিত্তিক কাজ, আয়-খরচ, সেটিংস)। ⚠ গ্রাফ/আজকের কার্ডের ভেতরে ডানে-বামে স্ক্রল ওই এলাকার নিজস্ব; পাতা বদলাতে ট্যাব বা খালি জায়গায় সোয়াইপ। এলিমেন্ট শুধু নতুন ধারকে সরানো, আইডি/হ্যান্ডলার অক্ষত। `goPage` নামটি অ্যাপের PDF-ফাংশনের, তাই পাতা বদলের ফাংশন `showPg`।

## ৬ পাতা (UI_Plan_3 অনুযায়ী; আগের ৪-ট্যাব ব্যবস্থার বদলে)
নিচে আইকন+নম্বর বার: **১ 💰 হিসাব · ২ 🎓 ক্লাস কার্ড · ৩ 📊 গ্রাফ (ডিফল্ট) · ৪ 🗓 আজকের কাজ · ৫ 📝 নৈমিত্তিক · ৬ 📋 পর্যালোচনা**। ট্যাপ বা সোয়াইপে পাতা বদল (গ্রাফ/আজকের কার্ডের ভেতরের স্ক্রল ওই এলাকার)।
- **গ্রাফ পাতা:** দিন|সপ্তাহ|মাস|বছর বোতাম (লুকানো `#mode` নির্বাচকের সঙ্গে সংযুক্ত), 📝 নৈমিত্তিক (৫-এ যায়), ⚙ সেটিংস (নিচে খোলে), ⋯ আরও টুল, ＋। গ্রাফের নিচে **⏳ পরবর্তী ১২ ঘণ্টা**: ছোট সময়রেখা (নামাজ-দাগ ও কাজের বার) + তালিকা (`dailyLists().next`)। মূল গ্রাফ SVG-তে ছায়া দেওয়া হয়নি।
- **আজকের কাজ:** হিরো (পরের নামাজ, বাকি সময়, পাঁচ ওয়াক্তের অবস্থা — চাপলে শিট), "এখন চলছে" কার্ডে ✅/❌/🏖 (মূল কাজ) বা ✅/⏭ (সাধারণ) — আগের ছোট-কাজ মোছার নিশ্চিতকরণসহ, তার নিচে আগের দিনের কার্ড।
- **নৈমিত্তিক:** প্রগতি-রিং (০/৩) + আগের ফর্ম ও তালিকা। **পর্যালোচনা:** ✅ ⏭ ⌛ ⏳ চিপ, নৈমিত্তিক অগ্রগতি কার্ড, আগের গণনা/টেবিল।
- **হিসাব:** আগের আয়-খরচ ফর্ম/সারাংশ। **ক্লাস কার্ড:** খোঁজা, তালিকা, ✎ সম্পাদনা, ▶ ক্লাস মোড, ＋ নতুন।
- শুধু-নামাজ অ্যাপে তিন পাতা: গ্রাফ, আজ, পর্যালোচনা (গ্রাফ ডিফল্ট)।
- বাদ/অপরিবর্তিত: ডেটা, রিমাইন্ডার-লজিক, নোটিফিকেশন-সারি, প্রিন্ট। পাতা বদলের ফাংশন `showPg` (`goPage` অ্যাপের PDF-ফাংশন)।

- **নৈমিত্তিক কাজের কার্ড (আজ ও ৫ নম্বর পাতা):** লেখার বদলে আইকন — 🔁 কতবার, ⏱ মিনিট, পিরিয়ড-আইকন; বোতাম ⏱[মি] ➕ (মিনিট যোগ) · ✅ (একবার শেষ) · 📄/🗒 (খুলুন) · ✎ (সম্পাদনা) · 🗑 (মুছুন)। সব বোতামে title/aria-label; হ্যান্ডলার ও ডেটা অপরিবর্তিত।

- নিচের বারে এখন শুধু আইকন (নম্বর নেই); প্রতিটিতে নাম title/aria-label হিসেবে আছে।

## পাতা-বিন্যাস (সর্বশেষ): গ্রাফ মাঝে (০)
নিচের আইকন-বার (নম্বর নেই), বাম→ডান: **💰 হিসাব (−৩) · 🎓 ক্লাস কার্ড (−২) · ⚙️ সেটআপ (−১) · 📊 গ্রাফ (০, ডিফল্ট) · 🗓 আজকের কাজ (১) · 📝 নৈমিত্তিক (২) · 📋 পর্যালোচনা (৩) · 💾 ব্যাকআপ ও ফাইল (৪)**। শুধু-নামাজ অ্যাপ: ⚙️ · 📊 · 🗓 · 📋 · 💾।
- ডিফল্ট পাতা নিশ্চিত করতে ইনিশিয়াল লেআউটের পর একাধিকবার (লোড/pageshow/টাইমার) গ্রাফে সরানো হয়; ব্যবহারকারী ছোঁয়ার পর থামে।
- **সেটআপ:** অবস্থান (অক্ষাংশ/দ্রাঘিমাংশ/UTC/পদ্ধতি), রিমাইন্ডার ও নোটিফিকেশন সেটিংস, অ্যাপ আপডেট, ছুটি — সব এক পাতায়।
- **গ্রাফ পাতা:** শুধু টুলবার (দিন/সপ্তাহ/মাস/বছর এক আইকন-মেনুতে, ＋), তারিখ/বুকমার্ক এক সারি (★ ☆), গ্রাফ, নিচে ⏳ পরবর্তী ১২ ঘণ্টার তালিকা। নামাজ-ডট ও কাজের সংক্ষিপ্ত-নামের লেজেন্ড লুকানো।
- **ব্যাকআপ ও ফাইল (শেষ পাতা):** ব্যাকআপ নামান/লোড (JSON), ছবি, প্রিন্ট, বছরের ফিতা, ক্যালকুলেটর।
- দিন-গ্রাফে নামাজের নাম/সময় রেখার পাশে নিচ থেকে উপরে (rotate -90), পরস্পর ও দিকের সংঘর্ষ এড়ানো হয়; লেখা শিরোনামের নিচে ও রেখার ভেতরেই। সপ্তাহ/মাস/বছরে কাজের ছোট নাম আগেই এভাবে ছিল।

## ছোট গোছানো (সর্বশেষ)
- **খরচ পাতা:** "খাত তালিকা ও নতুন খাত" ভাঁজযোগ্য (ডিফল্ট বন্ধ)।
- **গ্রাফ পাতা:** ওপরের সব অপশন এক লাইনে — 📆 মোড-মেনু · ‹ তারিখ › · ★ ☆ · ＋। তারিখ-রেঞ্জ লেখা লুকানো। গ্রাফের নামাজ-বৃত্তের নাম-লেখা (সব মোডে) বাদ; নামাজের নাম/সময় শুধু দিন-গ্রাফে রেখার পাশে লম্বালম্বি।
- **কাজ যোগ ফর্ম:** পুনরাবৃত্তি ৫ বোতাম আইকনসহ এক লাইনে (🎯 📅 🗓 🌙 🔢); বার (শনি…শুক্র) এক লাইনের টগল-বোতাম (একাধিক সময়ের বারসহ); "মূল কাজ / প্রক্সি" অফিস/মাদ্রাসায় লুকানো, সাধারণ ও ছোট কাজে থাকে।
- **আজ:** হিরো-কার্ডে পাঁচ ওয়াক্ত ডানে দুই কলামে, নিচের সারি বাদ।
- **নৈমিত্তিক:** "কখন দেখাবে" ৫ আইকন-বোতাম এক লাইনে (ড্রপডাউন বাদ), ইনপুট ওপরে, তালিকা নিচে।
- `[hidden]` সব এলিমেন্টে নিশ্চিতভাবে লুকায়।

## গ্রাফ-বার লেবেল ও আজ পাতা (সর্বশেষ)
- **দিন-গ্রাফের কাজের বার:** সংক্ষিপ্ত নাম বারে পুরো ধরলে ভেতরে; না ধরলে (বার ≥ ৩০px) ভেতরে "…" দিয়ে কাটা ও বারের সীমায় clip; আরও ছোট হলে পাশে (ডানে/বামে, ফাঁকা থাকলে)।
- **আজ পাতা:** শিরোনামের নিচের তারিখ ও আজকের কার্ডের তারিখ-লেখা বাদ; তারিখ শুধু হিরো-কার্ডের ওপরে মাঝখানে। "এখন চলছে" কার্ড বাদ — চলমান কাজ হিরোর নিচে এক লাইনে (নাম, সময়, ✅ ❌ 🏖 ছোট বোতাম এক সারিতে)। হিরো ছোট, দিনের তালিকা আরও ওপরে ও বেশি জায়গা।

## ক্লাস কার্ড: একদিনের কার্ড (বাগ-সংশোধন)
- **কারণ:** দিনের কার্ডের 📋 থেকে নতুন কার্ড বানালে তারিখ/স্লট পাঠানো হত না, কার্ড `date=''` (সব দিনের) হয়ে যেত; আবার 📋-এর সংখ্যা ও তালিকা কাজের সব কার্ড গুনত, তাই একই কার্ড প্রতিদিন দেখাত। ওয়িজেটের `lesson=` লিংকও শেষ-খোলা/একমাত্র কার্ড যেকোনো দিনে খুলত।
- **এখন:** দিনের 📋 থেকে বানানো কার্ডে ওই দিনের `date` (ও স্লট `sk`) বসে; 📋-এর সংখ্যা শুধু ওই দিনের কার্ডের; অন্য দিনে ফাঁকা। দিনের তালিকায় তারিখহীন পুরনো কার্ড "সব দিনের" ভাঁজে থাকে, 📌 "এই দিনের" চাপলে শুধু ওই দিনের হয়। টুলবার/ক্লাস কার্ড পাতা থেকে খুললে আগের মতো সব কার্ড। ওয়িজেট-লিংকে শুধু তারিখহীন বা ওই দিনের কার্ড বিবেচিত।

## দ্রুত চালু ও পপআপ-সেটিংস
- **চালু ধীর ছিল:** পাতা সাজানোর কোড মূল প্রথম রেন্ডারের পরে চলত (দুইবার ভারী রেন্ডার ও বারবার লেআউট), আর অর্ধেক-সাজানো পর্দা দেখা যেত। এখন সাজানো আগে হয়, প্রথম রেন্ডার একবার, আর "লোড হচ্ছে…" পর্দা ঢেকে রাখে (১৫ সেকেন্ডের ব্যর্থতা-ঢাল সহ)। ২৫টি কাজের পরীক্ষায় ক্ষণ ~২০৩৯ms → ~৭৩৬ms (ডেস্কটপ), ৪× ধীর CPU-তে ~৮.৩s → ~৩.২s।
- **সেটআপ পাতা:** ওপরে "🪟 পপআপ ও লক স্ক্রিন" কার্ড — অনুমতির অবস্থা, "অন্য অ্যাপের ওপর", "লক স্ক্রিন", "সব সেটিংস" বোতাম। নোটিফিকেশন সেটিংসে ভাসমান-পপআপ অংশ আবার ডিফল্টে খোলা।
- ডিপ-লিংক (`quick=note|cost`) এখন নিজ পাতায় যায় (ডিফল্ট-গ্রাফে ফেরত যায় না)।
- অ্যাপ নতুন করে ইনস্টল/সাইন-কী বদলালে "অন্য অ্যাপের ওপর দেখানো" ও লক-স্ক্রিন (full-screen intent) অনুমতি রিসেট হয়; তখন এই কার্ড থেকে আবার দিতে হবে।

## উইজেট: ঘড়ি বড় ও "এখন" ৩০ সেকেন্ড পিছিয়ে (Kotlin; কম্পাইল/ফোনে পরীক্ষা হয়নি)
- বড় উইজেটের চলমান ঘড়ি ৪৪sp→৬০sp, সেকেন্ড ২০sp→২৮sp (`task_widget.xml` ও `TaskWidgetProvider.kt`, গ্রাফের উচ্চতার হিসাবেও ৬০ ধরা)।
- `WidgetRenderer.NOW_LAG_MS = 30_000`: গ্রাফের এখন-রেখা/সময়-বক্স ও পরবর্তী-ওয়াক্তের গণনায় "এখন" ৩০ সেকেন্ড পিছনে। ঘড়ির TextClock ফোনের আসল সময়ই দেখায় (সেকেন্ডে বদলাতে TextClock অফসেট নেয় না)। ৩০ সেকেন্ড বদলাতে ওই ধ্রুবকটি বদলান।

## উইজেট ও পপআপ
- বড় ঘড়ি ৬৪sp, সেকেন্ড ৩০sp; সাধারণ কাজে ✗ বাদ। মূল ও ছোট কাজের নিয়ম অপরিবর্তিত।
- অনুমতি থাকলে সাধারণ কাজের আগাম রিমাইন্ডারেও full-screen intent যুক্ত হয়। Android ডিভাইসে যাচাই বাকি।

Commit: fix(widget): add skip for ordinary tasks, enlarge clock and extend reminder popup routing

- অ্যাপ খুললে (দিনে একবার) পপআপ/লক-স্ক্রিন অনুমতি না থাকলে সরাসরি সেটিংস-পাতায় যাওয়ার প্রস্তাব আসে।

- **কাজের প্রতিবেদন:** পর্যালোচনা পাতায় "📈 কাজের প্রতিবেদন"-এ কাজে চাপলে শুরু→শেষ পর্যন্ত ✅ ❌ ⌛ 🏖 ⏳ গণনা, শতাংশ, মাসভিত্তিক ছক ও মূল কাজের ছোট কাজের সারাংশ।
- **পপআপ:** `Reminders.show` এখন ওভারলে-অনুমতি না থাকলেও পপআপ চালু থাকলে খোলার চেষ্টা করে (ব্যর্থ হলে নোটিফিকেশন থাকে)। Android 10+ ব্যাকগ্রাউন্ড-অ্যাক্টিভিটি বিধি ও MIUI-এর আলাদা অনুমতিতে ফল ডিভাইসভেদে; ফোনে যাচাই বাকি।

## বড় আপডেট (গ্রাফ-পাতা, উইজেট, ক্লাস মোড)
- **গ্রাফ পাতা:** গ্রাফের নিচে এখন দিনের কার্ড (✓/✗/✎ চিহ্ন ও সম্পাদনা) — গ্রাফ দেখতে দেখতেই কাজ মার্ক করা যায়। বড় ফন্ট ও বড় বোতাম।
- **আজ পাতা:** হিরো (পরের নামাজ, বাকি সময়, এখন চলছে কাজ + ✅❌🏖) এবং নিচে ⏳ পরবর্তী ১২ ঘণ্টার সময়রেখা ও তালিকা।
- **উইজেট (কাজের তালিকা):** লেখা ১২.৫→১৫.৫sp, সময় ৯.৫→১১.৫sp, বোতাম ৩৬→৪৬dp, সারি ≥৫৪dp; তালিকা-অংশ ~৫৬%। ক্যালকুলেটর (উইজেট) ৯৮%×৯০% জানালা, বড় বোতাম/ফন্ট; অ্যাপের ভেতরের ক্যালকুলেটরের বোতাম বড়।
- **হোয়াইটবোর্ড:** বোর্ড এখন ৩×৪ পর্দা-চওড়া (দিক ধরে স্ক্রল/প্যান: 👆 টুল), কিনারার কাছে লিখলে নিজে বাড়ে (সর্বোচ্চ পিক্সেল সীমা সহ)। আগের লেখা একই জায়গায় থাকে (হিসাব পর্দার চওড়া অনুযায়ী)।
- **📍 স্টিকি নোট (পিডিএফ-পৃষ্ঠা):** 📍 টুলে চাপ দিয়ে ডট বসিয়ে নোট লিখুন; 👆/📍 অবস্থায় ডটে চাপলে নোট খোলে/সম্পাদনা/মোছা। নোট `db.ann`-এ `{k:'n',x,y,t,c}` রূপে; ব্যাকআপে `cleanStrokes` গ্রহণ করে (পিডিএফ-পৃষ্ঠাপিছু ≤১০০টি)।

- গ্রাফের নিচের কার্ড-সারি থেকে ‹ আজ › বোতাম সরানো হয়েছে (ডানে-বামে স্ক্রলই যথেষ্ট); আজকের কার্ডের তারিখ গাঢ় নীল ব্যাজে হাইলাইট।

## ক্লাস মোড: বোর্ড ও নোট (সর্বশেষ)
- **দুই আঙুলে স্ক্রল:** বোর্ড ও PDF-এ কলম/হাইলাইটার চালু থাকলেও দুই আঙুল একসঙ্গে টানলে পর্দা সরে (আঁকা বাতিল হয়); এক আঙুলে আঁকা।
- **Aa লেখা:** বোর্ডে চাপ → লিখুন, ছোট/মাঝারি/বড়; লেখায় চাপলে সম্পাদনা/মোছা; রাবারে মোছে। `lesson.board`-এ `{k:'t',x,y,t,c,s}`।
- **≡/▦/□:** বোর্ডের পেছন লাইন/গ্রিড/খালি (ব্রাউজার-সেটিং `board-bg`)।
- **🖼 PNG:** বোর্ডের লেখা-ভরা অংশ (পেছনসহ) ছবি করে `deliver()` দিয়ে সংরক্ষণ (সর্বোচ্চ ≈১৪ মেগাপিক্সেল)।
- **📒 নোট-তালিকা:** সব PDF-এর 📍 নোট (বই, পৃষ্ঠা, লেখা), খোঁজা যায়; চাপলে ওই পৃষ্ঠা খোলে।
- **AI প্রত্যাশা:** `docs/AI_DESIGN_EXPECTATION.md`।

- **গ্রাফ-পাতার দিন-কার্ড:** প্রস্থ এখন পর্দার প্রস্থ অনুযায়ী (`fitAg()`: তালিকার প্রস্থ − ১৬px, সর্বোচ্চ ৫২০px; আকার বদলালে ResizeObserver) — কার্ড পর্দার বাইরে যায় না।

## আপডেট-ইনস্টল ও পাতার ক্রম (সর্বশেষ)
- **সেটআপ পাতা** এখন একদম ডানে (পূর্ণ: …, ব্যাকআপ ও ফাইল, সেটআপ; শুধু-নামাজ: গ্রাফ, আজ, পর্যালোচনা, ফাইল, সেটআপ)। প্রথম খোলার পাতা গ্রাফই।
- **"প্রথমবার ফেইল, দ্বিতীয়বার সফল" — সম্ভাব্য কারণ ও সংশোধন (ফোনে যাচাই বাকি):**
  1. ব্যাকগ্রাউন্ডে আগে নামানো/অসমাপ্ত ইনস্টল-সেশন নতুন সেশনের সঙ্গে ঠোকাঠুকি করত → এখন নতুন সেশনের আগে পুরোনো সেশন বাতিল (`abandonSession`)।
  2. আধা-নামা বা নষ্ট APK → এখন আকার (GitHub-এর `size`/Content-Length) ও প্যাকেজ-নাম যাচাই, ব্যর্থ হলে ৩ বার পুনরায় চেষ্টা; আগের ফাইল মুছে নামানো।
  3. নিশ্চিতকরণ-পর্দা `BroadcastReceiver` থেকে খোলায় ব্যাকগ্রাউন্ড-নিষেধে আটকাত → এখন সামনে থাকা `UpdateActivity` খোলে।
  4. ব্যর্থতার বার্তায় এখন কোড ও কারণ দেখায়।

## আপডেট-খোঁজার সময় ও নৈমিত্তিক টাইমার
- **সেটআপ → 🔄 অ্যাপ আপডেট → "রোজ খোঁজার সময়":** সময় বাছলে (ডিফল্ট ০৬:৩০) রোজ ওই সময়ে আপডেট খোঁজা হয় (`Prefs.updTime`, `UpdateJobService.schedule`)। নতুন সময় আজ পেরিয়ে গেলে কাল থেকে, না পেরোলে আজই। মোড "বন্ধ" হলে সময়-ঘর লুকানো।
- **টাইমার (নৈমিত্তিক কাজের বাক্স):** ⏱ বাকি-সময় (মিনিট:সেকেন্ড, মূল সময় − আগের জমা) + ▶/⏸ + ⏹ জমা। জমা দিলে কাটা পুরো মিনিট `noteLog`-এ `part` হিসেবে যায় (বাকির বেশি নয়); পূর্ণ হলে `done`। একসঙ্গে একটিই চলে। অবস্থা `localStorage['nt-timer-v1']`-এ; অ্যাপ বন্ধ থাকলেও গোনা চলে (শুরুর সময় থেকে হিসাব)। বাকি ০ হলে নিজে জমা + কম্পন/বার্তা (অ্যাপ খোলা থাকলে)।

- **নৈমিত্তিক বাক্স (সংক্ষিপ্ত):** টাইমার (বাকি-সময়, ▶/⏸, ⏹) এখন 📅 🔁 ⏱ চিপের একই লাইনে ডানে, ছোট (৩০px); ইনপুট ও ➕ ✅ ✎ 🗑 এক লাইনে ছোট (৩৪px) — বাক্স ~৩৫% কম উঁচু।

## আপডেট: দুই ধরনের সময় ও ইনস্টল-ব্যর্থতার তথ্য
- **প্রতিদিন কোন সময়ে:** আগের মতো একবার (ডিফল্ট ০৬:৩০)।
- **কিছুক্ষণ পর পর (ঐচ্ছিক, চেকবক্সে চালু/বন্ধ):** মিনিট দিন (১৫–১৪৪০, ডিফল্ট ৩০); `JobScheduler` পর্যায়ক্রমিক কাজ (id 4244, অ্যান্ড্রয়েডের সর্বনিম্ন ১৫ মিনিট; ডোজ/ব্যাটারি-সাশ্রয়ে একটু দেরি হতে পারে)। দৈনিক কাজের (id 4243) "আজ চেক হয়েছে" হিসাবে এটি প্রভাব ফেলে না।
- **ইনস্টল ব্যর্থ হলে:** `InstallResultReceiver` কোড+বার্তা সংরক্ষণ করে (সেটআপ → অ্যাপ আপডেটে ⚠ লাইন + নোটিফিকেশন), এবং নামানো ফাইল দিয়ে নিজে একবার আবার চেষ্টা করে (হাতে দ্বিতীয়বার চাপার মতো)। সেশনে `USER_ACTION_NOT_REQUIRED` বাদ — সবসময় নিশ্চিতকরণ-পর্দা, যাতে আচরণ অনুমানযোগ্য।
- নৈমিত্তিক বাক্সে টাইমারের আগের ফাঁকা জায়গা বাদ।

- **পাতার ক্রম (ডান-হাতি সুবিধা):** বাঁ থেকে ডানে — সেটআপ, ব্যাকআপ ও ফাইল, হিসাব, ক্লাস কার্ড, **গ্রাফ**, আজ, নৈমিত্তিক, পর্যালোচনা। রোজকার পাতা ডান দিকে (বুড়ো আঙুলের নাগালে)। শুধু-নামাজ: সেটআপ, ফাইল, গ্রাফ, আজ, পর্যালোচনা। অ্যাপ গ্রাফেই খোলে।
- **"কাজ যোগ" পাতা (➕):** নিচের বারে গ্রাফের ঠিক ডানে নতুন পাতা `pgAdd`। টুলবারের ＋, গ্রাফে চাপা, দিন-কার্ডে নামাজের মাঝের ＋ — সবই `addPick(তারিখ, সময়)` ডাকে, যা এই পাতায় নিয়ে যায়: ওপরে ধরন-বাছাই (সাধারণ / অফিস-মাদ্রাসা), নিচে ফর্ম (আগের `#dlg` ডায়ালগ এখন এই পাতার ভেতরে স্থির ব্লক; `showModal/close` পাতা-নেভিগেশনে রূপান্তরিত)। সংরক্ষণ/বাতিল/মুছলে আগের পাতায় ফেরে। কাজ সম্পাদনা (✎)-ও এই পাতায় খোলে (ধরন-বাছাই লুকানো)। ছোট কাজের ＋ (`data-addsub`) ও প্রক্সি-যোগ একই পাতায়, ধরন আগে থেকে ঠিক।

- **গ্রাফ পাতা (সরল):** ওপরের ★ ☆ ＋ বোতাম লুকানো (কাজ যোগ এখন "➕ কাজ যোগ" পাতা থেকে)। গ্রাফের নিচের লাইন (`#bkdetail`) ও কাজ-চিপ (`#tasklegend`) এখন দিন-কার্ড স্ক্রলের সঙ্গে বদলায়: মাঝের কার্ডের তারিখ, "আজ" চিহ্ন ও কাজের সংখ্যা।

- **কাজ যোগের সময়:** গ্রাফ/দিন-কার্ডের ＋ থেকে এলে চাপা জায়গার তারিখ ও সময় ফর্মে বসে (সাধারণ ও অফিস/মাদ্রাসা দুই ধরনেই; ধরন বদলালেও থাকে)। সরাসরি "কাজ যোগ" পাতায় গেলে সময় = এখনকার সময় (৫ মিনিটে গোল করা)। কোনো স্থির ডিফল্ট (০৬:০০/০৮:০০–১৩:০০) নেই; শেষ-সময় ফাঁকা থাকে।

## উইজেট (কাজের তালিকা) — নতুন নকশা
- **সারি:** পুরো চওড়া (বাঁয়ে ফাঁকা জায়গা নেই); লেখা ২১sp, সময় ১৫sp; সারি ≥৭৬dp; বোতাম ৫৬dp (আগে ~৩৬dp)। চিহ্ন গ্রাফের রঙে: রম্বস = নৈমিত্তিক, বৃত্ত = নিয়মিত কাজ, বর্গ = নামাজ।
- **নৈমিত্তিক:** "সময় নেই" বাদ; শুধু "০/১০ মি · ০/২ বার"; বোতাম [⏱ মিনিট বাছাই] [✓ একবার শেষ]; নামে চাপলে ছোট-নোট ফর্ম।
- **নিয়মিত কাজ:** [📄 ক্লাস কার্ড, থাকলে] [✗] [✓]; নামে চাপলে সম্পাদনা।
- **নামাজ:** নামের নিচে পুরো চওড়ায় ৫টি বোতাম (`task_item_pray.xml`)।
- **কাঠামো:** ওপরে ঘড়ি+গ্রাফ; মাঝে "▲ উপরে" — তালিকা (স্ক্রল) — "▼ নিচে"; নিচে স্থির সারি: খরচ (আজ ও এ মাসের খরচ) · কাজ যোগ · ক্যালকুলেটর (একদম ডানে)। আগের ডান-পাশের বোতাম-কলাম, 📝 বোতাম, আয়/হাতে-আছের লেখা উইজেট থেকে সরানো (অ্যাপে আছে)।
- **আকার:** `minHeight 300dp`, `targetCellHeight 5`, `minResizeHeight 260dp` — আগের ৫×৩ জায়গায় ছোট লাগবে; উইজেট লম্বা (≈৫ সারি) করে নিন। Kotlin/XML কম্পাইল ও ফোনে পরীক্ষা বাকি।

- **উইজেটে নৈমিত্তিক কাজের ডকুমেন্ট-বোতাম:** নৈমিত্তিক কাজে ডকুমেন্ট (PDF+পৃষ্ঠা) বা নোট যোগ থাকলে সারিতে 📄 বোতাম আসে (`NoteInst.hasDocs`); চাপলে অ্যাপ ক্লাস মোডে ডকুমেন্ট খোলে (`op=note_doc` → `notedoc` প্যারামিটার → `openNoteDocs`)। বোতাম-ক্রম: [📄] [⏱] [✓]।

## বই পড়া: পৃষ্ঠা-গণনা ও সর্বশেষ পড়া
- **পৃষ্ঠা লক্ষ্য:** নৈমিত্তিক কাজে ঐচ্ছিক `pages` (প্রতিবার কত পৃষ্ঠা; লক্ষ্য = পৃষ্ঠা × বার)। নতুন কাজের ফর্মে 📖 ঘর; আগের কাজে "ডকুমেন্ট সম্পাদনা (✎)"-এ।
- **গণনা:** `noteLog`-এ নতুন ধরন `t:'pg'` (`m` = পৃষ্ঠা, ১–১০০০০০)। মিনিট (`part`) ও বারের (`done`) হিসাব অপরিবর্তিত — `pg` মিনিটে ধরা হয় না (JS `nInst` ও Kotlin `Planner.notes`)। পিরিয়ডের মোট পৃষ্ঠা `nInst().pg`।
- **বাক্সে:** "📖 ৭/২০ পৃ" চিপ, "📍 পৃ. ৪৫" (সর্বশেষ পড়া), এবং "কত পৃষ্ঠা পড়লেন" ঘর + ＋ বোতাম (পৃষ্ঠা লক্ষ্য বা ডকুমেন্ট থাকলে)।
- **সর্বশেষ পড়া সংরক্ষণ:** নৈমিত্তিক কাজের ডকুমেন্ট ক্লাস মোডে পড়ার সময় প্রতিটি পৃষ্ঠা-বদলে `n.docs[].p` হালনাগাদ ও সংরক্ষণ (আগে শুধু ✕ দিয়ে বন্ধ করলে হতো)। আবার খুললে ওই পৃষ্ঠা থেকে শুরু।
- **ক্লাস মোডে 📖＋:** (শুধু নৈমিত্তিক কাজের ডকুমেন্টে) চাপলে "কত পৃষ্ঠা পড়লেন?" — ডিফল্ট = শুরু-পৃষ্ঠা থেকে এখনকার পৃষ্ঠার পার্থক্য; যোগ করলে শুরু-পৃষ্ঠা এখনকারটিতে সরে।
- **উইজেট:** নৈমিত্তিক সারির লেখায় "· ৭/২০ পৃ" (লক্ষ্য থাকলে)। উইজেট থেকে পৃষ্ঠা যোগের বোতাম নেই।
- ব্যাকআপ আমদানি `pg` ও `pages` গ্রহণ করে।

## রানিং ডকুমেন্ট (ক্লাস মোড ছোট করা/ফেরা)
- **সমস্যা:** উইজেটের খরচ/গ্রাফ/কাজ যোগ চাপলে অ্যাপ আবার লোড হতো ও আগে খোলা ডকুমেন্ট (সংরক্ষিত ক্লাস-অবস্থা) নিজে থেকে পুরো পর্দায় ফিরে আসত।
- **এখন:** সংরক্ষিত অবস্থা ফিরলেও **ছোট (⏸) অবস্থায়**, পুরো পর্দায় নয়। নিচের বারের একদম ডানে "📄⏸" বোতাম (`#bnDoc`) — চাপলে ঠিক যেখানে ছিলেন (পৃষ্ঠা, জুম, ধাপ, বোর্ড) সেখান থেকে খোলে।
- **ছোট হয়:** ক্লাস মোডের ⌄ বোতামে, অ্যান্ড্রয়েড ব্যাকে (`MainActivity.onBackPressed` → JS `appBack()`), এবং অ্যাপ ব্যাকগ্রাউন্ডে গেলে (অন্য অ্যাপ/ফোনকল/স্ক্রিন বন্ধ)। ✕ দিলে পুরোপুরি বন্ধ (বোতাম চলে যায়)।
- **কাজের 📄 চাপলে:** ওই কাজের ডকুমেন্টই ছোট অবস্থায় থাকলে সোজা আগের জায়গা থেকে খোলে; নতুন কাজের হলে তার সর্বশেষ পড়া পৃষ্ঠা থেকে।
- ব্যাক-বোতাম: খোলা ডকুমেন্ট ছোট করে → খোলা ডায়ালগ বন্ধ করে → কাজ-যোগ ফর্ম বাতিল করে → (কিছু না থাকলে) অ্যাপ থেকে বেরোয়। আগের "ওয়েব-ইতিহাসে পেছনে যাওয়া" আর নেই (সেটাই পুরোনো পাতা/কুইক-লিংক আবার চালাত)।

## উইজেটে ডকুমেন্ট-বোতাম ও নিচের ✕
- **উইজেট:** অ্যাপে কোনো ডকুমেন্ট চলমান/থামানো থাকলে নিচের স্থির সারিতে নতুন বেগুনি "📄⏸ ডকুমেন্ট" বোতাম (খরচ · কাজ যোগ · ডকুমেন্ট · ক্যালকুলেটর)। চাপলে অ্যাপ খুলে সরাসরি ডকুমেন্ট আগের জায়গা থেকে চালু (`resume=1`)। অ্যাপ জানায় `AndroidBridge.docState(নাম)` → `Prefs.docRun` → উইজেট হালনাগাদ; ডকুমেন্ট বন্ধ হলে বোতামও যায়।
- **ক্লাস মোডের নিচের ✕:** নিচের বোতাম-সারির একদম ডানে লাল ✕ (`#clsClose2`) — ওপরের ✕-এর মতোই ডকুমেন্ট পুরোপুরি বন্ধ; এক হাতে নাগালে।

## ক্লাস মোডের নিচের নেভিগেশন বার (নতুন বিন্যাস)
স্ক্রিনের বাইরে চলে যাওয়া বোতামগুলো নিচের নেভিগেশন বারের দুই পাশে সরানো হয়েছে; মাঝখানে ◀◀ ◀ ▭ ▶ ▶▶ অপরিবর্তিত।
- **ডান (বেশি ব্যবহার, বুড়ো আঙুলের নাগালে):** ＋ জুম ইন · － জুম আউট · ↶ পূর্বাবস্থা · 🧮 ক্যালকুলেটর।
- **বাম (কম ব্যবহার):** 📒 নোটের তালিকা · ≡ বোর্ডের পেছন · 🖼 PNG · 🗑 সব মুছুন।
- ওপরের সারিতে শুধু টুল (👆 ✎ 🖍 📍 Aa ⌫ রং + জুম %), মাঝের সারিতে 📄 📖 ☰ ▢ ⫶⫶ 📖＋ ও ডানে ✕। বোতামের id অপরিবর্তিত, তাই JS-আচরণ একই।

## ক্লাস মোড: লেখা (Aa) ও রঙ
- **Aa লেখা এখন পিডিএফ ও হোয়াইটবোর্ড দুই জায়গাতেই:** Aa চেপে পৃষ্ঠার যেকোনো জায়গায় একবার চাপলে লেখার বাক্স খোলে; আকার (ছোট/মাঝারি/বড়) ও রং বাক্সেই বাছা যায়। আগের লেখায় চাপলে বদলানো/মুছা যায়; ⌫ রাবারেও মোছে। টুল বাছলে ৫ সেকেন্ড ব্যবহারবিধির হিন্ট দেখায় (`#toolHint`)।
- **রঙ-বোতাম** এখন 👆-এর ঠিক পরে, ✎ 🖍-এর বাঁ পাশে (রং আর কলম/হাইলাইট একসাথে)।
- টুল ও মাঝের সারির বোতাম মাঝ-বরাবর (vertical center) এবং পুরো সারি জুড়ে সমান ফাঁকে (`space-between`)।

## নেভিগেশন বারের পাশ বদল
ক্লাস মোডের নিচের বারে এখন **বামে** জুম ইন/আউট · ↶ · 🧮 (ধূসর), **ডানে** 📒 নোটের তালিকা · ≡ বোর্ডের পেছন · 🖼 PNG · 🗑 সব মুছুন (নীল, বেশি ব্যবহার)। 🗑 আগের মতোই মোছার আগে নিশ্চিত করতে বলে।

## নৈমিত্তিক কাজের ইনপুট (মিনিট · বার · পৃষ্ঠা)
- ⏱ 🔁 📖 আইকন ও "মিনিট/বার/পৃষ্ঠা" লেখা ছোট (১৫px/১০px); মাঝের ঘর বড় (১৮px, কেন্দ্রে, কমপক্ষে ৪ অঙ্ক) — ৩-৪ অঙ্ক পরিষ্কার দেখায়।
- পৃষ্ঠার ঘরের placeholder "০"।
- **পুরোনো কাজ সম্পাদনা (✎):** আগে শুধু ডকুমেন্ট/নোট/পৃষ্ঠা ছিল; এখন একই ৩-ঘরের সারিসহ নাম, মিনিট, বার ও পৃষ্ঠা বদলানো যায় (`#ndText/#ndMins/#ndTimes/#ndPages`)।

## উইজেট তালিকা: ন্যূনতম ৫টি কাজ ও বড় বোতাম
- **তালিকার নিয়ম (`TaskRows.build`):** আজকের বাকি কাজ + নৈমিত্তিক মিলিয়ে ৫টির কম হলে (`MIN_TASKS = 5`) পরের ১৪ দিনের মধ্যে সামনের দিনের **সাধারণ কাজ ও মূল কাজ** (যেমন মাদ্রাসা; মূল কাজের ভেতরের ছোট কাজ/ক্লাস বাদ; শুধু বাকি) সময়ক্রমে যোগ হয়, যতক্ষণ না ৫টি হয়। আজ ৫টি বা বেশি হলে কিছু যোগ হয় না; সব আজকেরই, নিচে স্ক্রল। আজ কিছু বাকি না থাকলে পুরোটাই সামনের দিনের কাজ।
- নামাজ শুধু আজকের (আগের মতো); সামনের দিনের নামাজ আসে না।
- সামনের দিনের সারিতে সময়ের আগে "আগামীকাল" বা "বার + তারিখ" লেবেল; ✓/✗ বোতাম নেই (শুধু দেখা, 📄 ক্লাস কার্ড থাকলে, নামে চাপলে সম্পাদনা)।
- সারির বোতাম ৫৬→৬৪dp, আইকন-প্যাডিং ১৬dp, সারির ন্যূনতম উচ্চতা ৮৬dp, শিরোনাম ২২sp; নামাজের পাঁচ বোতামও ৬৪dp।

## উইজেটের নিচের সারি: বড় বোতাম
সারির উচ্চতা ৮০→৯২dp; ডকুমেন্ট (weight ১.৩), কাজ যোগ (১.১) ও ক্যালকুলেটর (১.৩৫) চওড়া, খরচ ১.৪৫; আইকন ৩০–৩৪sp, লেখা ১৫–১৬sp।

## উইজেটের গ্রাফ ‹ › বোতাম
ঘড়ির ডানের ‹ এখন › বোতাম ৩০×২৬dp থেকে ৪০×৪২dp, চিহ্ন ২২sp→৩২sp, হালকা নীল গোলাকার পটভূমিসহ (`drawable/nav_btn.xml`) — চাপা সহজ। ডান কলামের ১১২dp সীমা অপরিবর্তিত, তাই ঘড়ি সরে না।

- সামনের দিনের মূল কাজের সারিতে শুধু "আগামীকাল · সময়" থাকে (আলাদা "মূল কাজ" লেখা নেই); উপস্থিত/অনুপস্থিত বোতাম ও ▾ তীর নেই।

## রুটিন সংরক্ষণে ডুপ্লিকেট (কারণ ও সমাধান)
- **কারণ:** রুটিনের কাজ "শ্রেণি·বিষয়" (`gk`) ধরে তৈরি হয়। কোনো বিষয়ের নাম/শ্রেণি বদলে (এমনকি অদৃশ্য বানান-পার্থক্যেও) আবার সংরক্ষণ করলে পুরোনো কাজ *আজ থেকে* বন্ধ (`until = গতকাল`) হয়, কিন্তু নতুন কাজ শুরু হতো মূল কাজের শুরুর তারিখ থেকে — ফলে গতকাল পর্যন্ত পুরোনো ও নতুন দুটোই দেখাত (প্রতি ক্লাস ২ বার); আজ-পরের দিনে ঠিক ২টি।
- **সমাধান:** (১) `applySched`: আগে থেকে রুটিনের কাজ থাকলে নতুন কাজ শুরু হয় *আজ* থেকে; চলমান কাজের শুরু আর পেছানো হয় না। (২) রুটিন ডায়ালগে "🔍 রুটিনের কাজ পরীক্ষা": সব রুটিন-কাজ (নাম, শুরু→শেষ, দিন) দেখায় ও ওভারল্যাপ ধরে; "🧹 ওভারল্যাপ ঠিক করুন" নতুনের শুরু পুরোনোর পরের দিনে সরায় (পুরোনো দিনের ইতিহাস পুরোনো কাজেই থাকে)।

## গ্রাফ-পাতার কাজের সারি: দুই লাইন
`#pgGraph #agenda .rw` এখন গ্রিড: বাঁয়ে দুই লাইন — ওপরে সময়, নিচে **সংক্ষিপ্ত নাম** (সর্বোচ্চ ৮ অক্ষর-গুচ্ছ, বেশি হলে …); ডানে বোতাম (৩৮px); সারির উচ্চতা ৪৪px (বোতাম + প্যাডিং)। সংক্ষিপ্ত নাম (`shortNm`): রুটিনের কাজে শুধু বিষয় ("দাখিল · ফিজিক্স" → "ফিজিক্স"), নইলে "ছোট নাম", নইলে শিরোনাম। পুরো নাম `title` অ্যাট্রিবিউটে; প্রিন্টে পুরো নামই।

## খরচ/আয়: সম্পাদনা, মোছা, ঐচ্ছিক বিবরণ
- বিবরণ/নোট আর বাধ্যতামূলক নয় (`required` বাদ; খালি থাকলে তালিকায় শুধু খাত ও টাকা)।
- এই মাসের তালিকার প্রতি সারিতে ✎ ও 🗑। ✎ চাপলে ফর্মে ধরন, টাকা, বিবরণ, খাত/নাম, তারিখ ভরে যায় ("✓ হালনাগাদ করুন", "✕ সম্পাদনা বাতিল"); একই id-র এন্ট্রি বদলায়। 🗑 নিশ্চিতকরণ চায়। ঋণের এন্ট্রিতে খাতের জায়গায় নাম সম্পাদনা হয়। সংরক্ষণে উইজেটের খরচ-সারাংশও হালনাগাদ হয়।

## কাজের প্রতিবেদন: লিংক, সামনের হিসাব, সম্পর্কিত কাজ
- কাজের নাম এখন লিংকের মতো: গ্রাফ-পাতার সারির নাম, পর্যালোচনার "আজ শেষ/বাদ/পরের ১২ ঘণ্টা" তালিকা, প্রতিবেদনের ভেতরের ছোট কাজ — চাপলে `rpdlg`-এ ওই কাজের প্রতিবেদন (`showJobRep`) খোলে; প্রতিবেদনের ভেতরে অন্য লিংকে চাপলে সেটাই বদলে দেখায়।
- নতুন অংশ (`extraRep`): **⏭ সামনে** — আজ বাকি, পরের ৭ ও ৩০ দিনে কত দিন/কত বার (ছুটি বাদ), শেষ পর্যন্ত মোট বাকি, পরের কাজ কবে; **🔗 একই নামের সব কাজ** — একই নাম ও একই মূল কাজের সব সংস্করণ মিলিয়ে মোট হিসাব ও আলাদা সারি।

## গ্রাফের ঘণ্টার অক্ষ
দিন-গ্রাফের আড়াআড়ি অক্ষ ও সপ্তাহ/মাস-গ্রাফের খাড়া অক্ষ (`axisG`, `dayInner`) — শুধু জোড় ঘণ্টা সাধারণ সংখ্যায়: 0, 2, 4, … 22, 24 ("00:00" ধাঁচ নয়)। দিন-গ্রাফের দুই প্রান্তের 0 ও 24 ভেতরমুখী সাজানো, যাতে কাটা না পড়ে। উইজেটের গ্রাফ (১২-ঘণ্টা ঘড়ি, ৩ ঘণ্টা পর পর) অপরিবর্তিত।

## বছরের গ্রাফ: মাসের নাম ৯০° কাত
বছরের গ্রাফে (`plotG`, দিনপ্রতি প্রস্থ `px < 6`) মাসের নাম নিচের স্ট্রিপে `rotate(-90)` — নিচ থেকে ওপরের দিকে পড়া যায়, ফালির ভেতরে ১১px বোল্ড; জানুয়ারি/প্রথম মাসে সালসহ। মাস ও সপ্তাহের গ্রাফে নাম আগের মতো আড়াআড়ি। PNG রপ্তানি ও প্রিন্টেও একই।

## গ্রাফের ঘণ্টার সংখ্যা: ২৪-এর পরে ০ নয়
- **অ্যাপের দিন-গ্রাফ (একটানা স্ক্রল):** প্রতিটি দিনের শুরুর "0" লুকানো (`text.z0`), শেষে "24" থাকে — পাশাপাশি দুই দিনে "240" দেখায় না। স্ক্রলে কোনো দিনের শুরু একদম বাম কিনারায় এলে (`showZero`) শুধু তখন "0" ফোটে। একক দিনের (PNG/প্রিন্ট) অক্ষে 0 ও 24 দুটোই থাকে।
- **উইজেটের গ্রাফ (`WidgetRenderer`):** ঘণ্টার সংখ্যা শুধু জোড় (বাংলা অঙ্কে ০, ২, ৪ … ২৪), ১২-ঘণ্টার ঘড়ির লেবেল নয়। মাঝরাত ভেতরে পড়লে শুধু "২৪"; একদম বাম কিনারায় এলে "০"। দুই কিনারার সংখ্যা ভেতরমুখী, যাতে কাটা না পড়ে।

## আনলক অবস্থায় পপআপ (ভাসমান ওভারলে)
**সমস্যা:** `setFullScreenIntent` শুধু ফোন লক/স্ক্রিন-বন্ধ থাকলে অ্যাক্টিভিটি খোলে (Android ডকুমেন্টেশন); আনলক অবস্থায় শুধু হেডস-আপ নোটিফিকেশন আসে। আবার ব্যাকগ্রাউন্ড থেকে `startActivity` চালানো Android 10+ এ আটকায় (ব্যতিক্রম: "অন্য অ্যাপের ওপর দেখানো" অনুমতি), MIUI-তে আরও কড়া।
**সমাধান:** 
- `PopupView.kt` — পপআপের ভিউ (মাঝে বার্তা, চারপাশে গোল বোতাম) এক জায়গায়।
- `ReminderOverlay.kt` — আনলক ও জাগ্রত অবস্থায় (`isUnlocked`) ভিউটি সরাসরি `TYPE_APPLICATION_OVERLAY` উইন্ডো হিসেবে বসায় (অ্যাক্টিভিটি চালানোর দরকার নেই)। বোতাম চাপলে বা নোটিফিকেশনের বোতামে কাজ হলে (`ReminderReceiver` → `ReminderOverlay.dismiss()`) সরে যায়; অ্যালার্মে `ringSec` সেকেন্ড, অন্যথায় ১৫ মিনিট পরে নিজে সরে।
- `ReminderPopupActivity.kt` — লক/স্ক্রিন-বন্ধ অবস্থায় আগের মতোই full-screen intent; ভিউ `PopupView` থেকে।
- `Reminders.show()`: আনলক + ওভারলে অনুমতি → ওভারলে; ব্যর্থ বা লক → অ্যাক্টিভিটি।
**অনুমতি:** সেটিংস → নোটিফিকেশন → পপআপ অংশে স্ট্যাটাস লাইনে "আনলক অবস্থায় পপআপ আনতে এটি দিতেই হবে" লেখা আসে; অ্যাপ খুললে দিনে একবার অনুমতি চায়।
**সীমা:** ওভারলেতে Back বোতাম কাজ করে না (ফোকাস নেয় না) — বন্ধ করতে পপআপের ✕ ("পরে"/"বন্ধ") বোতাম। Kotlin কম্পাইল ও বাস্তব ফোনে যাচাই বাকি।
