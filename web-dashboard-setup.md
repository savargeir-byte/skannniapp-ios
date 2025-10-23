# 🌐 SkanniApp Web Dashboard Setup Guide

## Firebase Configuration fyrir Vef

### Skref 1: Fá Web Config frá Firebase Console

1. Farðu á [Firebase Console](https://console.firebase.google.com/project/iceveflausnir/overview)
2. Veldu project: **iceveflausnir**
3. Smelltu á ⚙️ **Settings** → **Project Settings**
4. Scrollaðu niður að **"Your apps"**
5. Smelltu á **"Add app"** → **Web icon** (`</>`)
6. Gefðu app nafn: `SkanniApp Web Dashboard`
7. ✅ Hakaðu við **"Also set up Firebase Hosting"**
8. Smelltu **Register app**
9. Afritaðu `firebaseConfig` object-ið

### Skref 2: Búa til React Web Dashboard

```bash
# Búa til nýtt React app
npx create-react-app skanniapp-dashboard
cd skanniapp-dashboard

# Setja upp Firebase
npm install firebase

# Setja upp React Router
npm install react-router-dom

# Setja upp UI library (optional)
npm install @mui/material @emotion/react @emotion/styled

# Setja upp charts
npm install recharts

# Setja upp date picker
npm install date-fns
```

### Skref 3: Firebase Config í React App

Búðu til `src/firebase/config.js`:

```javascript
import { initializeApp } from 'firebase/app';
import { getAuth, GoogleAuthProvider } from 'firebase/auth';
import { getFirestore } from 'firebase/firestore';
import { getStorage } from 'firebase/storage';
import { getAnalytics } from 'firebase/analytics';

// TODO: Replace með þínum config frá Firebase Console
const firebaseConfig = {
  apiKey: "AIza...", // Þú færð þetta frá Firebase Console
  authDomain: "iceveflausnir.firebaseapp.com",
  projectId: "iceveflausnir",
  storageBucket: "iceveflausnir.firebasestorage.app",
  messagingSenderId: "368139082393",
  appId: "1:368139082393:web:...",
  measurementId: "G-..."
};

// Initialize Firebase
const app = initializeApp(firebaseConfig);

// Initialize services
export const auth = getAuth(app);
export const db = getFirestore(app);
export const storage = getStorage(app);
export const analytics = getAnalytics(app);
export const googleProvider = new GoogleAuthProvider();

export default app;
```

### Skref 4: Login Component

Búðu til `src/components/Login.jsx`:

```javascript
import { useState } from 'react';
import { signInWithEmailAndPassword, signInWithPopup } from 'firebase/auth';
import { auth, googleProvider } from '../firebase/config';

function Login() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');

  const handleEmailLogin = async (e) => {
    e.preventDefault();
    try {
      await signInWithEmailAndPassword(auth, email, password);
      // User is now logged in - sama authentication og app
    } catch (err) {
      setError(err.message);
    }
  };

  const handleGoogleLogin = async () => {
    try {
      await signInWithPopup(auth, googleProvider);
      // User is now logged in með Google
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div className="login-container">
      <h1>SkanniApp Dashboard</h1>
      
      <form onSubmit={handleEmailLogin}>
        <input
          type="email"
          placeholder="Netfang"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
        />
        <input
          type="password"
          placeholder="Lykilorð"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
        <button type="submit">Innskráning</button>
      </form>

      <div className="divider">eða</div>

      <button onClick={handleGoogleLogin}>
        Innskrá með Google
      </button>

      {error && <p className="error">{error}</p>}
    </div>
  );
}

export default Login;
```

### Skref 5: Protected Routes

Búðu til `src/components/PrivateRoute.jsx`:

```javascript
import { Navigate } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';

function PrivateRoute({ children }) {
  const { user, loading } = useAuth();

  if (loading) {
    return <div>Loading...</div>;
  }

  return user ? children : <Navigate to="/login" />;
}

export default PrivateRoute;
```

### Skref 6: Auth Hook

Búðu til `src/hooks/useAuth.js`:

```javascript
import { useState, useEffect } from 'react';
import { onAuthStateChanged } from 'firebase/auth';
import { auth } from '../firebase/config';

export function useAuth() {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const unsubscribe = onAuthStateChanged(auth, (user) => {
      setUser(user);
      setLoading(false);
    });

    return unsubscribe;
  }, []);

  return { user, loading };
}
```

### Skref 7: App Router

Uppfærðu `src/App.js`:

```javascript
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import Login from './components/Login';
import Dashboard from './components/Dashboard';
import InvoiceList from './components/InvoiceList';
import Settings from './components/Settings';
import PrivateRoute from './components/PrivateRoute';
import { useAuth } from './hooks/useAuth';

function App() {
  const { user } = useAuth();

  return (
    <BrowserRouter>
      <Routes>
        <Route 
          path="/login" 
          element={user ? <Navigate to="/" /> : <Login />} 
        />
        
        <Route 
          path="/" 
          element={
            <PrivateRoute>
              <Dashboard />
            </PrivateRoute>
          } 
        />
        
        <Route 
          path="/invoices" 
          element={
            <PrivateRoute>
              <InvoiceList />
            </PrivateRoute>
          } 
        />
        
        <Route 
          path="/settings" 
          element={
            <PrivateRoute>
              <Settings />
            </PrivateRoute>
          } 
        />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
```

### Skref 8: Dashboard Component

Búðu til `src/components/Dashboard.jsx`:

```javascript
import { useEffect, useState } from 'react';
import { collection, query, where, getDocs } from 'firebase/firestore';
import { db, auth } from '../firebase/config';
import { signOut } from 'firebase/auth';

function Dashboard() {
  const [invoices, setInvoices] = useState([]);
  const [stats, setStats] = useState({ total: 0, thisMonth: 0 });

  useEffect(() => {
    loadInvoices();
  }, []);

  const loadInvoices = async () => {
    const user = auth.currentUser;
    if (!user) return;

    // Sækja invoices frá sama Firebase project
    const q = query(
      collection(db, 'invoices'),
      where('userId', '==', user.uid)
    );

    const snapshot = await getDocs(q);
    const invoiceList = snapshot.docs.map(doc => ({
      id: doc.id,
      ...doc.data()
    }));

    setInvoices(invoiceList);

    // Calculate stats
    const total = invoiceList.reduce((sum, inv) => sum + inv.totalAmount, 0);
    const thisMonth = invoiceList
      .filter(inv => {
        const invDate = new Date(inv.date.seconds * 1000);
        const now = new Date();
        return invDate.getMonth() === now.getMonth() &&
               invDate.getFullYear() === now.getFullYear();
      })
      .reduce((sum, inv) => sum + inv.totalAmount, 0);

    setStats({ total, thisMonth });
  };

  const handleLogout = async () => {
    await signOut(auth);
  };

  return (
    <div className="dashboard">
      <header>
        <h1>SkanniApp Dashboard</h1>
        <button onClick={handleLogout}>Útskrá</button>
      </header>

      <div className="stats">
        <div className="stat-card">
          <h3>Reikningar í mánuði</h3>
          <p>{invoices.filter(inv => {
            const invDate = new Date(inv.date.seconds * 1000);
            const now = new Date();
            return invDate.getMonth() === now.getMonth();
          }).length}</p>
        </div>

        <div className="stat-card">
          <h3>Heildarupphæð þessa mánaðar</h3>
          <p>{stats.thisMonth.toLocaleString('is-IS')} kr.</p>
        </div>

        <div className="stat-card">
          <h3>Heildarupphæð alls</h3>
          <p>{stats.total.toLocaleString('is-IS')} kr.</p>
        </div>
      </div>

      <div className="invoice-list">
        <h2>Nýjustu reikningar</h2>
        <table>
          <thead>
            <tr>
              <th>Dagsetning</th>
              <th>Verslun</th>
              <th>Upphæð</th>
              <th>VSK</th>
              <th>Samtals</th>
            </tr>
          </thead>
          <tbody>
            {invoices.slice(0, 10).map(invoice => (
              <tr key={invoice.id}>
                <td>{new Date(invoice.date.seconds * 1000).toLocaleDateString('is-IS')}</td>
                <td>{invoice.vendorName}</td>
                <td>{invoice.amount.toLocaleString('is-IS')} kr.</td>
                <td>{invoice.vat.toLocaleString('is-IS')} kr.</td>
                <td>{invoice.totalAmount.toLocaleString('is-IS')} kr.</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

export default Dashboard;
```

---

## 🔑 Lykilatriði

### Authentication Flow:

1. **Notandi skráir sig inn á vefsíðu** með email/password eða Google
2. **Firebase Auth authenticated notanda** í sama project (`iceveflausnir`)
3. **Sama user UID** er notað í app og vef
4. **Firestore queries** nota `userId` til að sækja gögn
5. **Notandi getur skipt á milli app og vef** án þess að þurfa að login aftur

### Deildar auðkenning:

```
App (Android):
  Firebase Project: iceveflausnir
  User UID: abc123...
  
Web Dashboard:
  Firebase Project: iceveflausnir (SAMA!)
  User UID: abc123... (SAMA!)
  
Firestore:
  /invoices/{invoiceId}
    - userId: "abc123..." (SAMA!)
    - vendorName: "Bónus"
    - amount: 1234.50
```

### Öryggis reglur (Firestore):

```javascript
// Þegar þú ert búinn að setja upp web dashboard:

rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    
    // Invoices - aðeins notandi getur séð sína eigin
    match /invoices/{invoiceId} {
      allow read, write: if request.auth != null 
                         && request.auth.uid == resource.data.userId;
    }
    
    // Store templates - allir authenticated notendur geta lesið
    match /store_templates/{templateId} {
      allow read: if request.auth != null;
      allow write: if request.auth.token.role == 'admin';
    }
    
    // Account mappings - notandi getur séð sínar eigin
    match /account_mappings/{userId} {
      allow read, write: if request.auth != null 
                         && request.auth.uid == userId;
    }
  }
}
```

---

## 🚀 Deploy Web Dashboard

### Option 1: Firebase Hosting (mælt með)

```bash
# Install Firebase CLI
npm install -g firebase-tools

# Login
firebase login

# Initialize Firebase Hosting
firebase init hosting

# Veldu project: iceveflausnir
# Build directory: build
# Single page app: Yes

# Build React app
npm run build

# Deploy
firebase deploy --only hosting

# Þín vefsíða verður á:
# https://iceveflausnir.web.app
# eða
# https://iceveflausnir.firebaseapp.com
```

### Option 2: Custom Domain

```bash
# Add custom domain (e.g., dashboard.skanniapp.is)
firebase hosting:channel:deploy production
```

---

## 📱 App ↔️ Web Samþætting

### Þegar notandi er búinn að login á vef:

✅ **Automatic sync** - Room Database í app syncar við Firebase  
✅ **Realtime updates** - Breytingar á vef birtast í app (og öfugt)  
✅ **Sama authentication** - Eitt login fyrir bæði  
✅ **Shared data** - Allir reikningar eru á sama stað

### Dæmi um realtime sync:

1. Notandi skannar reikning í **app** → Vistar í Room
2. **SyncWorker** sendir í Firebase (þegar online)
3. **Web dashboard** sér nýja reikninginn strax (realtime listener)
4. Notandi getur **breytt** reikning á vef
5. **App** sækir breytingar næst þegar sync keyrir

---

## 🔐 Security Checklist

- [ ] Firebase Security Rules settar upp
- [ ] CORS configuration fyrir API calls
- [ ] Environment variables fyrir API keys
- [ ] HTTPS only (automatic með Firebase Hosting)
- [ ] Session timeout configuration
- [ ] Rate limiting fyrir API

---

**Næstu skref:**

1. Sækja Firebase Web Config frá Console
2. Búa til React app með authentication
3. Deploy á Firebase Hosting
4. Test login flow (vef → app)
5. Add dashboard features

Viltu að ég búi til complete React app skeleton með öllum þessum features?
