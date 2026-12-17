
// =========================================================
// QUALITRACK AUTH — connected to Spring Boot backend
// =========================================================

const $ = (id) => document.getElementById(id);

const API_BASE_URL =
    window.location.hostname === "localhost" ||
    window.location.hostname === "127.0.0.1"
        ? "http://localhost:8080/api"
        : "https://qualitrack-n0ku.onrender.com/api";

// =========================================================
// INITIALIZATION
// =========================================================

$("currentYear").textContent = new Date().getFullYear();

const passwordInput = $("password");
const passwordToggle = $("passwordToggle");
const loginForm = $("loginForm");
const formMessage = $("formMessage");
const submitButton = loginForm.querySelector('button[type="submit"]');

// =========================================================
// PASSWORD VISIBILITY TOGGLE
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

    // Select storage based on Remember Me.
    const storage = rememberMe
        ? localStorage
        : sessionStorage;

    // Remove previous authentication data.
    localStorage.removeItem("qualitrackToken");
    localStorage.removeItem("qualitrackUser");

    sessionStorage.removeItem("qualitrackToken");
    sessionStorage.removeItem("qualitrackUser");

    // Store JWT.
    storage.setItem(
        "qualitrackToken",
        data.token
    );

    // Store basic user information.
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
// LOGIN API INTEGRATION
// =========================================================

loginForm.addEventListener("submit", async (event) => {

    event.preventDefault();

    clearErrors();

    const email = $("email").value.trim();
    const password = passwordInput.value;

    // Validate inputs.
    if (!validateForm(email, password)) {
        return;
    }

    // Prevent multiple submissions.
    if (submitButton) {
        submitButton.disabled = true;
    }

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

        // Safely parse backend response.
        let data;

        try {
            data = await response.json();
        } catch {
            throw new Error(
                "Invalid response received from the server."
            );
        }

        // Handle backend errors.
        if (!response.ok) {
            throw new Error(
                data.message ||
                data.detail ||
                "Invalid email or password."
            );
        }

        // Ensure JWT exists.
        if (!data.token) {
            throw new Error(
                "Login succeeded but no authentication token was returned."
            );
        }

        // Save token and user information.
        saveUserSession(data);

        showMessage(
            data.message || "Login successful! Opening dashboard...",
            "success"
        );

        // Redirect to dashboard.
        window.location.href = "dashboard.html";

    } catch (error) {

        console.error("Login error:", error);

        showMessage(
            error.message || "Unable to connect to the server.",
            "error"
        );

    } finally {

        if (submitButton) {
            submitButton.disabled = false;
        }
    }
});

// =========================================================
// GOOGLE OAUTH PLACEHOLDER
// =========================================================

$("googleButton").addEventListener("click", () => {

    showMessage(
        "Google sign-in will be enabled after OAuth integration.",
        "info"
    );

});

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
