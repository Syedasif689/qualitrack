
import { initializeNavigation } from "./navigation.js";
import { initializeOverview } from "./overview.js";
import { initializeAnalysis } from "./analysis.js";
import { initializeMetrics } from "./metrics.js";
import { initializeRecommendations } from "./recommendations.js";
import { initializeSettings } from "./settings.js";
import { initializeAnalysisHistory } from "./analysis-history.js";

// =========================================================
// QUALITRACK DASHBOARD — AUTHENTICATED VERSION
// =========================================================

// Backend configuration
const API_BASE_URL =
    window.location.hostname === "localhost" ||
    window.location.hostname === "127.0.0.1"
        ? "http://localhost:8080/api"
        : "https://qualitrack-n0ku.onrender.com/api";

// =========================================================
// SESSION MANAGEMENT
// =========================================================

function getSession() {

    // Check both persistent and temporary storage.
    const token =
        localStorage.getItem("qualitrackToken") ||
        sessionStorage.getItem("qualitrackToken");

    const userData =
        localStorage.getItem("qualitrackUser") ||
        sessionStorage.getItem("qualitrackUser");

    if (!token || !userData) {
        return null;
    }

    try {

        const user = JSON.parse(userData);

        if (!user || !user.email) {
            return null;
        }

        return {
            token,
            user
        };

    } catch (error) {

        console.error("Invalid session data:", error);
        return null;
    }
}

// =========================================================
// CLEAR AUTHENTICATION SESSION
// =========================================================

function clearSession() {

    localStorage.removeItem("qualitrackToken");
    localStorage.removeItem("qualitrackUser");

    sessionStorage.removeItem("qualitrackToken");
    sessionStorage.removeItem("qualitrackUser");
}

// =========================================================
// REDIRECT TO LOGIN
// =========================================================

function redirectToLogin() {

    clearSession();

    window.location.replace("login.html");
}

// =========================================================
// VALIDATE JWT WITH BACKEND
// =========================================================

async function validateSession() {

    const session = getSession();

    if (!session) {
        redirectToLogin();
        return null;
    }

    try {

        const response = await fetch(
            `${API_BASE_URL}/test/protected`,
            {
                method: "GET",

                headers: {
                    "Authorization": `Bearer ${session.token}`
                }
            }
        );

        // Invalid or expired token.
        if (response.status === 401 || response.status === 403) {

            console.warn("Session expired or unauthorized.");

            redirectToLogin();
            return null;
        }

        if (!response.ok) {
            throw new Error(
                "Unable to verify your authentication session."
            );
        }

        const data = await response.json();

        // Verify the backend identity.
        if (
            !data.email ||
            data.email.toLowerCase() !==
            session.user.email.toLowerCase()
        ) {

            console.warn("Session identity mismatch.");

            redirectToLogin();
            return null;
        }

        return session;

    } catch (error) {

        console.error("Session verification failed:", error);

        showConnectionError();

        return null;
    }
}

// =========================================================
// BACKEND CONNECTION ERROR
// =========================================================

function showConnectionError() {

    const content = document.getElementById("dashboard-content");

    if (!content) return;

    content.innerHTML = `
        <div style="
            padding: 40px;
            text-align: center;
        ">
            <h2>Unable to connect to QualiTrack</h2>

            <p>
                We couldn't verify your login session.
                Please check whether the backend is running.
            </p>

            <button id="retryConnection">
                Try Again
            </button>
        </div>
    `;

    document
        .getElementById("retryConnection")
        ?.addEventListener("click", () => {
            window.location.reload();
        });
}

// =========================================================
// DISPLAY USER PROFILE
// =========================================================

function initializeProfile(user) {

    const nameElement =
        document.getElementById("profileName");

    const emailElement =
        document.getElementById("profileEmail");

    const avatarElement =
        document.getElementById("profileAvatar");

    if (nameElement) {
        nameElement.textContent =
            user.fullName || "User";
    }

    if (emailElement) {
        emailElement.textContent =
            user.email || "";
    }

    if (avatarElement) {

        const firstLetter =
            (user.fullName || "U")
                .trim()
                .charAt(0)
                .toUpperCase();

        avatarElement.textContent = firstLetter;
    }
}

// =========================================================
// LOAD HTML COMPONENTS
// =========================================================

async function loadComponent(containerId, filePath) {

    const container =
        document.getElementById(containerId);

    if (!container) {
        throw new Error(
            `Container not found: ${containerId}`
        );
    }

    const response = await fetch(filePath);

    if (!response.ok) {
        throw new Error(
            `Failed to load component: ${filePath}`
        );
    }

    container.innerHTML = await response.text();
}

// =========================================================
// LOAD DASHBOARD PAGES
// =========================================================

async function loadPage(pageName) {
console.log("Requested dashboard page:", pageName);
    const content =
        document.getElementById("dashboard-content");

    try {

        const pagePath = new URL(
    `pages/${pageName}.html`,
    window.location.href
);
 

const response = await fetch(pagePath);

if (!response.ok) {
    throw new Error(
        `Failed to load page: ${pagePath.pathname} (${response.status})`
    );
}

        if (!response.ok) {
            throw new Error(
                `Failed to load page: ${pageName}`
            );
        }

        content.innerHTML = await response.text();

        // Initialize the selected page.
        switch (pageName) {

            case "overview":
                initializeOverview();
                break;

            case "analysis":
                initializeAnalysis();
                break;

            case "metrics":
                initializeMetrics();
                break;

            case "settings":
    initializeSettings();
    break;

            case "recommendations":
                initializeRecommendations();
                break;
          case "history":
    console.log("History initializer found!");
    initializeAnalysisHistory();
    break;


            default:
                console.warn(
                    `No initializer registered for ${pageName}`
                );
        }

    } catch (error) {

        console.error("Page loading error:", error);

        content.innerHTML = `
            <div class="page-error">
                <h2>Unable to load this page.</h2>
                <p>Please try again later.</p>
            </div>
        `;
    }
}

// =========================================================
// LOGOUT
// =========================================================

function initializeLogout() {

    const logoutButton =
        document.getElementById("logoutButton");

    if (!logoutButton) return;

    logoutButton.addEventListener("click", () => {

        const confirmed = window.confirm(
            "Are you sure you want to log out?"
        );

        if (!confirmed) return;

        clearSession();

        window.location.replace("login.html");
    });
}

// =========================================================
// THEME MANAGEMENT — SUN / MOON SWITCH
// =========================================================

function applySavedTheme() {

    const savedTheme =
        localStorage.getItem("qualitrackTheme") || "dark";

    let actualTheme = savedTheme;

    if (savedTheme === "system") {

        actualTheme = window.matchMedia(
            "(prefers-color-scheme: dark)"
        ).matches ? "dark" : "light";
    }

    document.documentElement.dataset.theme = actualTheme;
}

function initializeThemeToggle() {

    const themeToggle =
        document.getElementById("themeToggle");

    if (!themeToggle) {
        console.error("Theme toggle button not found!");
        return;
    }

    function updateToggle() {

        const currentTheme =
            document.documentElement.dataset.theme || "dark";

        const nextTheme =
            currentTheme === "dark" ? "light" : "dark";

        themeToggle.setAttribute(
            "aria-label",
            `Switch to ${nextTheme} mode`
        );

        themeToggle.setAttribute(
            "title",
            `Switch to ${nextTheme} mode`
        );
    }

    themeToggle.addEventListener("click", () => {

        const currentTheme =
            document.documentElement.dataset.theme || "dark";

        const nextTheme =
            currentTheme === "dark" ? "light" : "dark";

        // Save preference.
        localStorage.setItem("qualitrackTheme", nextTheme);

        // Apply theme.
        document.documentElement.dataset.theme = nextTheme;

        // Synchronize Settings dropdown if available.
        const themeSelect =
            document.getElementById("themePreference");

        if (themeSelect) {
            themeSelect.value = nextTheme;
        }

        updateToggle();

        window.dispatchEvent(
            new CustomEvent("qualitrack-theme-change", {
                detail: {
                    theme: nextTheme,
                    preference: nextTheme
                }
            })
        );

        console.log("QualiTrack theme changed:", nextTheme);
    });

    window.addEventListener(
        "qualitrack-theme-change",
        updateToggle
    );

    updateToggle();

    console.log("Theme toggle initialized successfully.");
}

// =========================================================
// INITIALIZE DASHBOARD
// =========================================================

async function initializeDashboard() {

    // Apply saved theme before dashboard initialization.
    applySavedTheme();

    // 1. Verify the authentication session.
    const session = await validateSession();

    if (!session) {
        return;
    }

    try {

        // 2. Load dashboard components.
        await Promise.all([

            loadComponent(
                "sidebar-container",
                "components/sidebar.html"
            ),

            loadComponent(
                "header-container",
                "components/header.html"
            )
            

        ]);
        // Initialize Sun / Moon theme switch.
initializeThemeToggle();

        // 3. Display logged-in user.
        initializeProfile(session.user);

        // 4. Initialize logout if its button exists.
        initializeLogout();

        // 5. Initialize navigation.
        initializeNavigation(loadPage);

        // 6. Load default dashboard page.
        await loadPage("overview");

    } catch (error) {

        console.error(
            "Dashboard initialization failed:",
            error
        );

        const content =
            document.getElementById("dashboard-content");

        if (content) {
            content.innerHTML =
                "<h2>Unable to initialize dashboard.</h2>";
        }
    }
}

// =========================================================
// START APPLICATION
// =========================================================

initializeDashboard();
