# Email Notification Setup fyrir SkanniApp

## Markmið
Tryggja að iceveflausnir@gmail.com fái tölvupóst þegar:
1. Notandi samþykkir skilmála (Terms of Use)
2. Villa kemur upp í appinu (uncaught exceptions)

## Lausn: Make.com Webhook + Gmail

### Skref 1: Búa til Make.com Webhook

1. Farðu á [Make.com](https://www.make.com) og skráðu þig inn (eða búðu til aðgang)
2. Búðu til nýtt "Scenario"
3. Bættu við "Webhooks" → "Custom Webhook" sem trigger
4. Afritaðu webhook URL-ið sem birtist

### Skref 2: Bæta við Gmail módúl

1. Bættu við "Gmail" → "Send an Email" módúl
2. Tengdu Gmail aðganginn þinn (iceveflausnir@gmail.com)
3. Settu upp email fields:
   - **To**: `iceveflausnir@gmail.com`
   - **Subject**: `{{subject}}` (frá webhook data)
   - **Content**: `{{body}}` (frá webhook data)
4. Virkjaðu scenario-ið

### Skref 3: Uppfæra Android kóðann

Opnaðu `ErrorReporter.kt` og skiptu út `WEBHOOK_URL`:

```kotlin
private const val WEBHOOK_URL = "https://hook.eu1.make.com/YOUR_ACTUAL_WEBHOOK_ID"
```

Settu inn þitt webhook URL frá Make.com.

### Skref 4: Test

1. Byggðu appið og settu í símann
2. Samþykktu skilmála í fyrsta skipti - þú ættir að fá email
3. Ef villa kemur upp (t.d. crash) færðu email með stack trace

---

## Alternative: EmailJS (Einfaldara fyrir test)

Ef þú vilt einfalda þetta enn frekar:

1. Farðu á [EmailJS.com](https://www.emailjs.com)
2. Búðu til aðgang og service (Gmail)
3. Búðu til email template
4. Afritaðu Service ID, Template ID, og Public Key
5. Notaðu EmailJS JavaScript SDK í Android með WebView eða nota REST API beint

---

## Núverandi Staða

✅ `ErrorReporter.kt` - Tilbúinn til að senda error reports og terms acceptance
✅ `TermsOfUseScreen.kt` - Kallar á ErrorReporter þegar samþykkt
✅ `SkanniApplication.kt` - Fangar uncaught exceptions og sendir email

⚠️ **Vantar**: Webhook URL þarf að vera uppsett í `ErrorReporter.kt`

---

## Fallback

Ef webhook/email sendingin bregst, er `logToFile()` aðferð til staðar sem geymir upplýsingarnar locally og hægt er að endursenda síðar.

---

## Permissions

Engin ný permissions þörf - OkHttp notar núverandi INTERNET permission.
