
import { auth, database } from "./firebase-config.js";

import {
    onAuthStateChanged,
    signOut
} from "https://www.gstatic.com/firebasejs/13.4.0/firebase-auth.js";

import {
    ref,
    get
} from "https://www.gstatic.com/firebasejs/13.4.0/firebase-database.js";

const accountPanel =
    document.getElementById("accountPanel");

const accountName =
    document.getElementById("accountName");

const accountEmail =
    document.getElementById("accountEmail");

const logoutButton =
    document.getElementById("logoutButton");

// Kiem tra phien dang nhap
onAuthStateChanged(auth, async (user) => {
    if (!user) {
        window.location.replace("/login.html");
        return;
    }

    accountPanel.hidden = true;

    accountName.textContent =
        user.displayName || "Người chơi";

    accountEmail.textContent = user.email || "";

    try {
        // Lay ho so tu Realtime Database
        const profileRef = ref(
            database,
            "users/" + user.uid
        );

        const snapshot = await get(profileRef);

        if (snapshot.exists()) {
            const profile = snapshot.val();

            accountName.textContent =
                profile.username ||
                user.displayName ||
                "Người chơi";
        }

    } catch (error) {
        console.error(
            "Khong tai duoc ho so:",
            error
        );

        // Van hien thi tai khoan Firebase Auth
    }

    accountPanel.hidden = false;
});

// Dang xuat
logoutButton.addEventListener("click", async () => {
    logoutButton.disabled = true;
    logoutButton.textContent = "Đang đăng xuất...";

    try {
        await signOut(auth);

        sessionStorage.removeItem("caro.playerId");
        sessionStorage.removeItem("caro.room");
        sessionStorage.removeItem("caro.role");

        window.location.replace("/login.html");

    } catch (error) {
        console.error(error);

        alert("Đăng xuất thất bại. Vui lòng thử lại.");

        logoutButton.disabled = false;
        logoutButton.textContent = "Đăng xuất";
    }
});
