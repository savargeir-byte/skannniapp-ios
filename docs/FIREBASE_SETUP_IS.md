# Firebase – Skref fyrir skref (Íslenska)

Þetta skjal leiðir þig í gegnum alla uppsetningu Firebase fyrir appið:
- Auðkenning (Google Sign‑In)
- Cloud Firestore (gagnagrunnur)
- Cloud Storage (myndageymsla)
- App Check (Debug og Play Integrity)
- Reglur (Firestore og Storage)
- SHA fingraför, google‑services.json, og staðfesting á virkni
- Valfrjálst: "Central learning" (learningData) uppsetning

Forsendur apps:
- Package name (applicationId): `is.iceveflausnir.skanniapp`
- Firestore svæði: mælt með `europe-west1`
- Storage bucket: `iceveflausnir.firebasestorage.app`

> Ath.: Appið notar Firestore (ekki Realtime Database) og hleður myndum í Storage undir notanda (`users/{uid}/invoices`). Google Sign‑In er notað til að auðkenna notendur.

---

## 1) Búa til Firebase verkefni

1. Farið á https://console.firebase.google.com
2. Smellið á "Add project" (Bæta við verkefni) → gefið verkefninu nafn.
3. Tengið (valkvætt) Google Analytics ef þið viljið, annars sleppið.
4. Bíðið þar til verkefnið er tilbúið og smellið "Continue".

## 2) Skrá Android appið og sækja google‑services.json

1. Í Firebase Console → Project Overview → Add app → Veljið Android.
2. Android package name: `is.iceveflausnir.skanniapp`
3. App nickname: t.d. "SkanniApp (Debug/Release)" (valfrjálst).
4. SHA fingraför (sjá næsta kafla) má bæta strax eða síðar.
5. Sækið `google-services.json` og setjið í verkefnið undir: `app/google-services.json`
6. Haltu áfram (Next) þar til lokið (skipta má yfir á kóðaskref seinna ef þegar er búið að bæta við Firebase SDK í build.gradle).

### 2.1) Finna SHA‑1 og SHA‑256 fingraför (Android)

- Debug keystore (sjálfgefið):
  - Staðsetning á Windows: `%USERPROFILE%\.android\debug.keystore`
  - Keytool (frá Android Studio JBR): `C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe`

```powershell
# SHA‑1 og SHA‑256 fyrir debug keystore
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" `
  -list -v -alias androiddebugkey `
  -keystore "$env:USERPROFILE\.android\debug.keystore" `
  -storepass android -keypass android
```

- Release/Upload keystore (ef þið eruð með `upload-keystore.jks`):
```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" `
  -list -v -alias <ALIAS> `
  -keystore "C:\GitHub\New-SkanniApp\upload-keystore.jks"
# Sláið inn lykilorð þegar beðið er um það
```

- Einnig má nota Gradle:
```powershell
# Í rót verkefnis (C:\GitHub\New-SkanniApp)
./gradlew.bat signingReport
```

Afritið SHA‑1 og SHA‑256 gildi inn í Firebase Console → Project Settings → Your apps → Android appið → "SHA certificate fingerprints" → Add fingerprint.

## 3) Virkja Firebase vörur

1. Authentication → Sign‑in method → Enable „Google".
   - Engin sérstilling nauðsynleg hér nema SHA fingraför séu til staðar undir Android appinu.
2. Firestore Database → "Create database" → Start in production mode → Veljið svæði `europe-west1`.
3. Storage → "Get started" → veljið svæði (sami landfræðilegi hópur og Firestore er góður kostur).

> Ath.: Appið er þegar tengt við Firebase SDK í Gradle skrám (í þessu repo). Mikilvægast er að `google-services.json` sé rétt sett í `app/` og að App Check/Authentication séu stillt rétt.

## 4) App Check

Appið notar:
- Debug builds: App Check Debug Provider (virkt í kóða fyrir debug)
- Release builds: Play Integrity Provider

Skref:
1. Firebase Console → Build → App Check → Veljið Android appið `is.iceveflausnir.skanniapp`.
2. Setjið upp "Play Integrity" sem Provider fyrir Release.
3. Fyrir Debug er Debug Provider notaður sjálfkrafa í debug buildum (engin Play þjónusta þarf). 
4. Þegar allt er virkt og prófað, í App Check → "Enforce" má kveikja á Enforcement fyrir Firestore og Storage (mælst er til að prófa fyrst áður en Enforce er virkjað).

> Minnispunktur: Ef einhverjir tengjast án App Check (t.d. gamlir buildar) geta þeir fengið 403 villur þegar Enforce er virkt.

## 5) Reglur (Security Rules)

### 5.1) Firestore Rules

Appið les/skrifar undir `users/{uid}/invoices` og central learning undir `learningData/...`.

Byrjið einfalt (krefst innskráðs notanda og ver notandagögn milli notenda):

```rules
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {

    // Notendagögn: users/{uid}/...
    match /users/{uid}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == uid;
    }

    // Central learning: lesa fyrir alla, skrifa aðeins ef innskráður (val eftir þörf)
    match /learningData/{doc=**} {
      allow read: if true; // eða takmarka ef þið viljið
      allow write: if request.auth != null; // þrengja ef þið viljið aðeins stjórnenda
    }
  }
}
```

> Ath.: App Check er framfylgt á vörustigi (Console) en ekki í Firestore rules tungumálinu. Virkið App Check enforcement í Console þegar þið eruð tilbúin.

### 5.2) Storage Rules

Appið hleður myndum í `users/{uid}/invoices/...` í geymslu (Storage).

```rules
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {

    // Notandamyndir: users/{uid}/...
    match /users/{uid}/{allPaths=**} {
      allow read, write: if request.auth != null && request.auth.uid == uid;
    }

    // (Valfrjálst) Central learning ef geymt í Storage (sjaldnar notað):
    match /learningData/{allPaths=**} {
      allow read: if true;
      allow write: if request.auth != null; 
    }
  }
}
```

Virkjið App Check enforcement fyrir Storage þegar prófanir ganga.

## 6) Authentication (Google Sign‑In)

1. Authentication → Sign‑in method → Google → Enable.
2. Project Settings → Your apps → Android → Bætið við SHA‑1 og SHA‑256 fingraförum fyrir bæði Debug og Release byggingar.
3. `google-services.json` inniheldur `client/oauth_client` m.t.t. `default_web_client_id` sem appið notar sjálfkrafa.
4. Ef þið notið sérstakt Google Cloud Project/OAuth Consent, tryggið að "Publishing status" sé gilt og að SHA fingraför samræmist appinu.

## 7) Staðfesting að allt virki

1. Byggið og setjið upp debug APK á síma (við erum þegar með handhæg Powershell script í verkefninu).
2. Opnið appið, veljið Google‑innskráningu og staðfestið að innskráning heppnist.
3. Gerið skönnun og veljið að vista.
4. Staðfestið í Firebase Console:
   - Firestore → `users/{UID}/invoices` (ný skjöl myndast með lýsigögnum/greiningu)
   - Storage → `users/{UID}/invoices/` (mynd/skrá hlaðin upp)
   - App Check → Requests sjást sem "Verified" fyrir Debug/Release eftir því sem við á

### 7.1) Fljót prófun á loggum (valkvætt)

- Fylgist með logcat (t.d. í Android Studio eða með ADB) til að sjá "Firestore", "Storage", "AppCheck" skilaboð á meðan vistun fer fram.
- Í þessu repo er script til að taka lifandi logga (sjá `scripts/capture-live-logs.ps1`).

## 8) "Central learning" (valfrjálst en mælt með)

Appið getur lesið/skrifað mynstralærdóm sem hjálpar við betri greiningu á reikningum.

- Búið til ef ekki þegar:
  - Collection: `learningData`
  - Document: `metadata`
  - Subcollections (dæmi):
    - `ocrLearningPatterns`
    - `amountPatterns`
    - `performanceMetrics`

Lágmarks uppsetning (dæmi):
- `learningData/metadata` (document) getur geymt stöðugildi og útgáfur.
- `learningData/metadata/amountPatterns/decimal_patterns` (document) með reitum eins og:
```json
{
  "comma_as_decimal": true,
  "known_currency_symbols": ["kr", "ISK", "kr."]
}
```
- `learningData/metadata/amountPatterns/total_amount_patterns` (document) með reitum eins og:
```json
{
  "keywords": ["samtals", "heildarupphæð", "total", "amount due"],
  "strip_suffixes": ["kr", "kr."]
}
```

> Nöfn og uppsetning geta verið sveigjanleg — appið styður að lesa þessi gögn til að bæta greiningu. Ef skjöl vantar mun appið samt virka en getur nýtt minna af sértækum mynstrum.

## 9) Algeng vandamál og lausnir

- Engin gögn sjást í Firebase → Gakktu úr skugga um að þú sért að skoða Firestore (ekki Realtime Database) og að notandi sé innskráður.
- Storage upload bilar → Athuga `users/{uid}` slóð í reglum og að `google-services.json` passi við appið.
- Google Sign‑In bilar á símum annarra → Vantar líklega réttar SHA fingraför fyrir þeirra build eða rangt package name. Bætið við í Project Settings.
- App Check 403 villur → Enforce virkt áður en debug/release var sett rétt upp. Slökkvið tímabundið á Enforce á meðan prófun stendur yfir eða ljúkið stillingum.
- Svæðisstillingar → Veljið sama svæði/landfræðilega hópa fyrir Firestore og Storage til að lágmarka leynd.

## 10) Gátlisti (stutt samantekt)

- [ ] Firebase Project búið til
- [ ] Android app `is.iceveflausnir.skanniapp` skráð
- [ ] `google-services.json` í `app/`
- [ ] SHA‑1/SHA‑256 (Debug og Release) skráð í Project Settings
- [ ] Authentication → Google virkt
- [ ] Firestore búið til (europe-west1) + reglur settar
- [ ] Storage virkjað + reglur settar
- [ ] App Check stillt (Debug provider fyrir debug, Play Integrity fyrir release); Enforce þegar tilbúið
- [ ] (Valkvætt) `learningData` uppsett í Firestore
- [ ] Staðfest: Innskráning, skönnun, vistun → gögn sjást í Firestore/Storage

---

### Hvar eru lykilskrár í þessu repo?

- `app/google-services.json` – Firebase app stillingar
- `app/build.gradle` og `build.gradle.kts` – Firebase SDKs, BuildConfig o.fl.
- `SplashActivity.kt` – Kveikir á App Check provider eftir build tegund
- `FirebaseAuthService.kt` – Google Sign‑In
- `FirebaseDataService.kt` – Firestore/Storage samskipti
- `IcelandicInvoiceParser.kt` – Úrvinnsla á texta með mynstrum
- `FirebaseLearningService.kt` / `UserFeedbackManager.kt` – Central learning

Ef þú vilt, get ég sett inn sniðmát fyrir fyrstu `learningData` skjölin beint í Firestore fyrir þig (láttu mig vita).
