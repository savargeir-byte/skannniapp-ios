# 📱 Firebase Android App Setup - io.github.saeargeir.skanniapp

Þessar leiðbeiningar sýna þér hvernig á að bæta við nýjum Android app í Firebase Console með réttum package name.

---

## ⚠️ **VANDAMÁLIÐ:**
- **App package name:** `io.github.saeargeir.skanniapp` 
- **Firebase config:** `com.example.notescanner`
- **Þessi mismunur þarf að laga!**

---

## 🎯 **LAUSN: BÆTA VIÐ NÝJUM ANDROID APP**

### Skref 1: Fara í Firebase Console
1. **Opnaðu:** `https://console.firebase.google.com`
2. **Veldu project:** `iceveflausnir`
3. **Gakktu úr skugga um að þú sért í réttu project**

### Skref 2: Opna Project Settings
1. **Smelltu á tannhjólið** (⚙️) efst til vinstri við project nafnið
2. **Veldu "Project settings"** úr dropdown
3. **Þú ert núna í Project Settings**

### Skref 3: Finna "Your apps" Section
1. **Skrollaðu niður** þar til þú sérð **"Your apps"**
2. **Þú ættir að sjá núverandi app:** `com.example.notescanner`
3. **Við munum fyrst eyða gamla app-inu og síðan bæta við nýju**

### Skref 4: Eyða gamla Android App (MIKILVÆGT!)
1. **Finndu app-ið:** `com.example.notescanner`
2. **Smelltu á þrjá punkta** (⋮) við hliðina á app-inu
3. **Veldu "Delete app"** úr dropdown
4. **Staðfestu eyðinguna** með því að smella "Delete"
5. **App-ið hverfur úr listanum**

### Skref 5: Bæta við nýjum Android App
1. **Smelltu á Android ikonið** (🤖) í "Your apps" section
2. **Eða smelltu "+ Add app"** og veldu **Android**
3. **Popup opnast: "Add Firebase to your Android app"**

### Skref 6: Fylla út App Information
1. **Android package name:** Skrifaðu nákvæmlega `io.github.saeargeir.skanniapp`
2. **App nickname (optional):** Skrifaðu `SkanniApp`
3. **Debug signing certificate SHA-1 (optional):** Láttu vera tómt í bili
4. **Smelltu "Register app"**

### Skref 7: Download google-services.json
1. **Popup sýnir "Download and then add config file"**
2. **Smelltu "Download google-services.json"**
3. **Skráin downloads á tölvuna þína**
4. **Smelltu "Next"**

### Skref 8: Skipta út google-services.json
1. **Opnaðu File Explorer**
2. **Farðu í:** `C:\GITHUB\new+skanni\New-SkanniApp\app\`
3. **Eyddu gömlu** `google-services.json` skránni
4. **Afritaðu nýju** `google-services.json` úr Downloads í `app\` möppuna
5. **Staðfestu að skráin sé á réttum stað**

### Skref 9: Skip Firebase SDK Steps
1. **Firebase Console spyr um SDK setup**
2. **Smelltu "Next"** (við erum þegar með SDK)
3. **Smelltu "Next"** aftur (við erum þegar með dependencies)
4. **Smelltu "Continue to console"**

### Skref 10: Staðfesta Setup
1. **Í Project Settings**, þú ættir núna að sjá **eitt Android app:**
   - `io.github.saeargeir.skanniapp` (nýja)
2. **App-ið ætti að vera með "✓ Config file uploaded"**

---

## 🔍 **VERIFICATION - ATHUGA AÐ ALLT SÉ RÉTT**

### Athuga nýja google-services.json
1. **Opnaðu:** `app\google-services.json` í VS Code
2. **Leitaðu að:** `"package_name": "io.github.saeargeir.skanniapp"`
3. **Staðfestu að þú sért með rétt package name**

### Athuga build.gradle
1. **Opnaðu:** `app\build.gradle`
2. **Staðfestu að þú hafir:**
   ```gradle
   android {
       namespace 'io.github.saeargeir.skanniapp'
       defaultConfig {
           applicationId 'io.github.saeargeir.skanniapp'
   ```

### Test Build (valfrjálst)
1. **Í VS Code terminal:**
   ```powershell
   .\gradlew.bat clean
   .\gradlew.bat build
   ```
2. **Ef engir errors:** Allt er rétt uppsett!

---

## ✅ **HVAÐ GERÐIST:**

### Áður:
- ❌ **Package mismatch:** App vs Firebase config
- ❌ **Authentication mun ekki virka**
- ❌ **Firebase features munu ekki virka**

### Núna:
- ✅ **Package names passa:** `io.github.saeargeir.skanniapp`
- ✅ **Firebase config passar við app**
- ✅ **Authentication mun virka**
- ✅ **Firestore mun virka**
- ✅ **Cloud Storage mun virka**

---

## 🚀 **NÆSTU SKREF**

1. **Build og test app-ið**
2. **Test Firebase Authentication**
3. **Test Firestore connection**
4. **Gamla app-ið er þegar eytt** ✅

---

## 🆘 **TROUBLESHOOTING**

### Ef þú sérð "You already have an app with that package name":
**Þetta er algengur Firebase cache vandamál!**

#### Lausn A: Clear Firebase Cache
1. **Close Firebase Console tab alveg**
2. **Clear browser cache:**
   - **Chrome:** Ctrl+Shift+Del → "Cached images and files" → Clear
   - **Firefox:** Ctrl+Shift+Del → "Cache" → Clear
3. **Restart browser**
4. **Opnaðu Firebase Console aftur**
5. **Prófaðu að bæta við app aftur**

#### Lausn B: Incognito/Private Mode
1. **Opnaðu Incognito/Private browser window**
2. **Farðu í Firebase Console**
3. **Sign in aftur**
4. **Prófaðu að bæta við app**

#### Lausn C: Bíða í 5-10 mínútur
1. **Firebase getur tekið tíma að "eyða" app alveg úr cache**
2. **Bíddu í 5-10 mínútur**
3. **Prófaðu aftur**

#### Lausn D: Nota aðeins örlítið öðruvísi package name
1. **Notaðu:** `io.github.saeargeir.skanniapp2`
2. **Eða:** `is.iceveflausnir.skanniapp`
3. **Þú þarft þá líka að breyta í build.gradle**

### Ef þú getur ekki eytt gamla app-inu:
1. **Athugaðu að þú hafir admin réttindi á project-inu**
2. **Prófaðu í öðrum browser**
3. **Ef það virkar ekki, notaðu:** `io.github.saeargeir.skanniapp2`

### Ef download virkar ekki:
1. **Prófaðu í öðrum browser**
2. **Athugaðu popup blocker**
3. **Prófaðu incognito mode**

### Ef build fails:
1. **Clean project:** `.\gradlew.bat clean`
2. **Athugaðu að google-services.json sé í réttri möppu**
3. **Staðfestu package names**

---

## 🎉 **TILBÚINN!**

Þegar þú hefur lokið þessum skrefum:
- ✅ Firebase config passar við app package name
- ✅ Authentication mun virka
- ✅ Cloud sync mun virka
- ✅ Appið er tilbúið fyrir Firebase features

**🚀 Næsta skref:** Test Firebase integration í appinu!