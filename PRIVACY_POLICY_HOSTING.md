# 🔗 Privacy Policy Hosting Setup

## 📄 Host Privacy Policy Online

Google Play Store krefst þess að privacy policy sé aðgengileg á internetinu.

### **Option 1: GitHub Pages (Recommended)**

1. **Create new repository**: `skanniapp-privacy`
2. **Upload privacy policy**: `docs/privacy-policy.html`  
3. **Enable GitHub Pages** í repo settings
4. **URL verður**: `https://iceveflausnir.github.io/skanniapp-privacy/privacy-policy.html`

### **Option 2: Netlify/Vercel**

1. **Upload** `docs/` folder til Netlify
2. **Get free URL**: `https://skanniapp-privacy.netlify.app/privacy-policy.html`

### **Option 3: Firebase Hosting**

```bash
# In docs/ folder
firebase init hosting
firebase deploy
```

**URL**: `https://iceveflausnir.web.app/privacy-policy.html`

---

## 🚀 **Quick Setup með GitHub Pages**

```powershell
# Create new repo on GitHub: iceveflausnir/skanniapp-privacy
# Then:

git clone https://github.com/iceveflausnir/skanniapp-privacy.git
cd skanniapp-privacy
mkdir docs
copy ..\New-SkanniApp\docs\privacy-policy.html docs\
git add .
git commit -m "Add privacy policy"
git push origin main

# Enable GitHub Pages í repo settings → Pages → Source: main branch /docs folder
```

---

## 📋 **Next Steps**

1. ✅ Create GitHub repo fyrir privacy policy
2. ✅ Upload privacy policy HTML
3. ✅ Enable GitHub Pages  
4. ✅ Update Play Store listing með réttri URL
5. ✅ Test að URL virki

**Privacy Policy URL**: `https://iceveflausnir.github.io/skanniapp-privacy/privacy-policy.html`