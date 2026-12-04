
import { initializeApp }
    from "https://www.gstatic.com/firebasejs/13.4.0/firebase-app.js";

import { getAuth }
    from "https://www.gstatic.com/firebasejs/13.4.0/firebase-auth.js";

import { getDatabase }
    from "https://www.gstatic.com/firebasejs/13.4.0/firebase-database.js";

const firebaseConfig = {
    apiKey: "AIzaSyCdBre_bxlNsxjTr1ISj0oYKKrlwSlyaGA",
    authDomain: "caroonline-0607ctu.firebaseapp.com",
    databaseURL: "https://caroonline-0607ctu-default-rtdb.asia-southeast1.firebasedatabase.app",
    projectId: "caroonline-0607ctu",
    storageBucket: "caroonline-0607ctu.firebasestorage.app",
    messagingSenderId: "144191638031",
    appId: "1:144191638031:web:5557954a72835ed71b717a"
};

const app = initializeApp(firebaseConfig);

const auth = getAuth(app);
const database = getDatabase(app);

export { app, auth, database };
