
// =========================================================
// QUALITRACK AUTH — EMAIL + GOOGLE LOGIN
// =========================================================

const $ = (id) => document.getElementById(id);

const API_BASE_URL =
    window.location.hostname === "localhost" ||
    window.location.hostname === "127.0.0.1"
        ? "http://localhost:8080/api"
        : "https://qualitrack-n0ku.onrender.com/api";

const GOOGLE_CLIENT_ID =
    "330540790233-r83mb85t27pnuue9hpj1i12lsp5vq7qr.apps.googleusercontent.com";

// =========================================================
// INITIALIZATION
// =========================================================

$("currentYear").textContent = new Date().getFullYear();

const passwordInput = $("password");
const passwordToggle = $("passwordToggle");
const loginForm = $("loginForm");
const formMessage = $("formMessage");
const submitButton = loginForm.querySelector('button[type="submit"]');
const googleButton = $("googleButton");

// =========================================================
// PASSWORD VISIBILITY
// =========================================================

passwordToggle.addEventListener("click", () => {

    const showing = passwordInput.type === "text";

    passwordInput.type = showing ? "password" : "text";
    passwordToggle.textContent = showing ? "Show" : "Hide";

    passwordToggle.setAttribute(
        "aria-label",
        showing ? "Show password" : "Hide password"
    );

    passwordToggle.setAttribute(
        "aria-pressed",
        String(!showing)
    );
});

// =========================================================
// FORM ERROR HANDLING
// =========================================================

function setError(inputId, errorId, message) {

    const input = $(inputId);
    const error = $(errorId);

    error.textContent = message;

    input.closest(".input-wrap").classList.toggle(
        "has-error",
        Boolean(message)
    );
}

function clearErrors() {

    setError("email", "emailError", "");
    setError("password", "passwordError", "");

    formMessage.textContent = "";
}

function showMessage(message, type = "info") {

    formMessage.textContent = message;
    formMessage.className = `form-message ${type}`;
}

// =========================================================
// EMAIL VALIDATION
// =========================================================

function isValidEmail(email) {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
}

function validateForm(email, password) {

    let valid = true;

    if (!email) {

        setError(
            "email",
            "emailError",
            "Please enter your email address."
        );

        valid = false;

    } else if (!isValidEmail(email)) {

        setError(
            "email",
            "emailError",
            "Enter a valid email address."
        );

        valid = false;
    }

    if (!password) {

        setError(
            "password",
            "passwordError",
            "Please enter your password."
        );

        valid = false;
    }

    return valid;
}

// =========================================================
// SAVE AUTHENTICATION SESSION
// =========================================================

function saveUserSession(data) {

    const rememberMe = $("rememberMe").checked;

    const storage = rememberMe
        ? localStorage
        : sessionStorage;

    localStorage.removeItem("qualitrackToken");
    localStorage.removeItem("qualitrackUser");

    sessionStorage.removeItem("qualitrackToken");
    sessionStorage.removeItem("qualitrackUser");

    storage.setItem("qualitrackToken", data.token);

    storage.setItem(
        "qualitrackUser",
        JSON.stringify({
            id: data.id,
            fullName: data.fullName,
            email: data.email,
            role: data.role
        })
    );
}

// =========================================================
// COMMON AUTHENTICATION RESPONSE HANDLER
// =========================================================

async function processAuthResponse(response) {

    let data;

    try {
        data = await response.json();
    } catch {
        throw new Error(
            "Invalid response received from the server."
        );
    }

    if (!response.ok) {
        throw new Error(
            data.message ||
            data.detail ||
            "Authentication failed."
        );
    }

    if (!data.token) {
        throw new Error(
            "Authentication succeeded but no token was returned."
        );
    }

    saveUserSession(data);

    showMessage(
        data.message || "Login successful! Opening dashboard...",
        "success"
    );

    window.location.href = "dashboard.html";
}

// =========================================================
// EMAIL + PASSWORD LOGIN
// =========================================================

loginForm.addEventListener("submit", async (event) => {

    event.preventDefault();

    clearErrors();

    const email = $("email").value.trim();
    const password = passwordInput.value;

    if (!validateForm(email, password)) {
        return;
    }

    submitButton.disabled = true;

    showMessage("Signing in...", "info");

    try {

        const response = await fetch(
            `${API_BASE_URL}/auth/login`,
            {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    email,
                    password
                })
            }
        );

        await processAuthResponse(response);

    } catch (error) {

        console.error("Login error:", error);

        showMessage(
            error.message || "Unable to connect to the server.",
            "error"
        );

    } finally {

        submitButton.disabled = false;
    }
});

// =========================================================
// GOOGLE ID TOKEN AUTHENTICATION
// =========================================================

async function handleGoogleCredential(googleResponse) {

    showMessage("Verifying your Google account...", "info");

    try {

        if (!googleResponse || !googleResponse.credential) {
            throw new Error("Google did not return a valid credential.");
        }

        const response = await fetch(
            `${API_BASE_URL}/auth/google`,
            {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    credential: googleResponse.credential
                })
            }
        );

        await processAuthResponse(response);

    } catch (error) {

        console.error("Google login error:", error);

        showMessage(
            error.message || "Google sign-in failed. Please try again.",
            "error"
        );
    }
}

// =========================================================
// GOOGLE IDENTITY SERVICES INITIALIZATION
// =========================================================

function initializeGoogleSignIn() {

    if (!window.google || !window.google.accounts ||
        !window.google.accounts.id) {

        showMessage(
            "Google sign-in could not be loaded. Please refresh the page.",
            "error"
        );

        return;
    }

    window.google.accounts.id.initialize({

        client_id: GOOGLE_CLIENT_ID,

        callback: handleGoogleCredential

    });

    window.google.accounts.id.renderButton(
        googleButton,
        {
            type: "standard",
            theme: "outline",
            size: "large",
            text: "continue_with",
            shape: "rectangular",
            logo_alignment: "left",
            width: 320
        }
    );
}

// =========================================================
// LOAD GOOGLE IDENTITY SERVICES
// =========================================================

function loadGoogleIdentityServices() {

    const script = document.createElement("script");

    script.src = "https://accounts.google.com/gsi/client";
    script.async = true;
    script.defer = true;

    script.onload = initializeGoogleSignIn;

    script.onerror = () => {
        showMessage(
            "Unable to load Google sign-in. Check your internet connection.",
            "error"
        );
    };

    document.head.appendChild(script);
}

loadGoogleIdentityServices();

// =========================================================
// CLEAR VALIDATION ERRORS WHILE TYPING
// =========================================================

["email", "password"].forEach((id) => {

    $(id).addEventListener("input", () => {

        const errorId = id === "email"
            ? "emailError"
            : "passwordError";

        if ($(errorId).textContent) {
            setError(id, errorId, "");
        }
    });
});

// =========================================================
// END OF QUALITRACK AUTH
// =========================================================
