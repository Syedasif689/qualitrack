
// =========================================================
// QUALITRACK REGISTRATION — EMAIL + GOOGLE AUTHENTICATION
// =========================================================

const $ = (id) => document.getElementById(id);

const API_BASE_URL =
    window.location.hostname === "localhost" ||
    window.location.hostname === "127.0.0.1"
        ? "http://localhost:8080/api"
        : "https://qualitrack-n0ku.onrender.com/api";

const GOOGLE_CLIENT_ID =
    "330540790233-r83mb85t27pnuue9hpj1i12lsp5vq7qr.apps.googleusercontent.com";

$("currentYear").textContent = new Date().getFullYear();

const registerForm = $("registerForm");
const formMessage = $("formMessage");
const googleButton = $("googleButton");

// =========================================================
// MESSAGE HANDLING
// =========================================================

function showMessage(message, type = "info") {
    formMessage.textContent = message;
    formMessage.className = `form-message ${type}`;
}

// =========================================================
// PASSWORD VISIBILITY
// =========================================================

function attachPasswordToggle(inputId, buttonId) {

    const input = $(inputId);
    const button = $(buttonId);

    if (!input || !button) return;

    button.addEventListener("click", () => {

        const showing = input.type === "text";

        input.type = showing ? "password" : "text";
        button.textContent = showing ? "Show" : "Hide";

        button.setAttribute(
            "aria-label",
            showing ? "Show password" : "Hide password"
        );

        button.setAttribute("aria-pressed", String(!showing));
    });
}

attachPasswordToggle("password", "passwordToggle");
attachPasswordToggle("confirmPassword", "confirmToggle");

// =========================================================
// FIELD ERROR HANDLING
// =========================================================

function setError(inputId, errorId, message) {

    const input = $(inputId);
    const errorElement = $(errorId);

    if (!input || !errorElement) return;

    errorElement.textContent = message;

    const wrap = input.closest(".input-wrap");

    if (wrap) {
        wrap.classList.toggle("has-error", Boolean(message));
    }
}

// =========================================================
// EMAIL VALIDATION
// =========================================================

function isValidEmail(email) {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
}

// =========================================================
// PASSWORD STRENGTH
// =========================================================

function passwordScore(password) {

    let score = 0;

    if (password.length >= 8) score++;

    if (/[a-z]/.test(password) && /[A-Z]/.test(password)) {
        score++;
    }

    if (/\d/.test(password)) score++;

    if (/[^A-Za-z0-9]/.test(password)) score++;

    return score;
}

function updateStrength() {

    const password = $("password").value;
    const score = password ? passwordScore(password) : 0;

    const bars = document.querySelectorAll(".strength-track span");
    const label = $("strengthLabel");

    const colors = [
        "#ff7b83",
        "#ffbd69",
        "#64a6ff",
        "#58dfb0"
    ];

    const labels = [
        "Weak",
        "Fair",
        "Good",
        "Strong"
    ];

    bars.forEach((bar, index) => {

        bar.style.background =
            index < score
                ? colors[score - 1]
                : "rgba(174, 190, 255, .16)";
    });

    if (label) {

        label.textContent = score
            ? labels[score - 1]
            : "No rating";

        label.style.color = score
            ? colors[score - 1]
            : "#77819b";
    }
}

$("password").addEventListener("input", updateStrength);

// =========================================================
// SAVE GOOGLE AUTHENTICATION SESSION
// =========================================================

function saveUserSession(data) {

    // Registration page has no Remember Me option.
    // Use sessionStorage for the Google sign-up session.

    localStorage.removeItem("qualitrackToken");
    localStorage.removeItem("qualitrackUser");

    sessionStorage.removeItem("qualitrackToken");
    sessionStorage.removeItem("qualitrackUser");

    sessionStorage.setItem("qualitrackToken", data.token);

    sessionStorage.setItem(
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
        throw new Error("Invalid response received from the server.");
    }

    if (!response.ok) {
        throw new Error(
            data.message ||
            data.detail ||
            "Authentication failed."
        );
    }

    if (!data.token) {
        throw new Error("No authentication token was returned.");
    }

    saveUserSession(data);

    showMessage(
        data.message || "Google sign-up successful!",
        "success"
    );

    window.location.href = "dashboard.html";
}

// =========================================================
// EMAIL REGISTRATION
// =========================================================

registerForm.addEventListener("submit", async (event) => {

    event.preventDefault();

    const fields = {
        fullName: "nameError",
        email: "emailError",
        password: "passwordError",
        confirmPassword: "confirmError"
    };

    Object.entries(fields).forEach(([inputId, errorId]) => {
        setError(inputId, errorId, "");
    });

    $("termsError").textContent = "";
    formMessage.textContent = "";

    const name = $("fullName").value.trim();
    const email = $("email").value.trim().toLowerCase();
    const password = $("password").value;
    const confirmPassword = $("confirmPassword").value;

    let valid = true;

    // Name validation
    if (name.length < 2 || name.length > 100) {

        setError(
            "fullName",
            "nameError",
            "Name must contain 2 to 100 characters."
        );

        valid = false;
    }

    // Email validation
    if (!email) {

        setError(
            "email",
            "emailError",
            "Please enter your email address."
        );

        valid = false;

    } else if (!isValidEmail(email) || email.length > 150) {

        setError(
            "email",
            "emailError",
            "Enter a valid email address."
        );

        valid = false;
    }

    // Password validation
    if (
        password.length < 8 ||
        password.length > 72 ||
        !/[a-z]/.test(password) ||
        !/[A-Z]/.test(password) ||
        !/\d/.test(password)
    ) {

        setError(
            "password",
            "passwordError",
            "Use 8–72 characters with uppercase, lowercase and at least one number."
        );

        valid = false;
    }

    // Confirm password
    if (!confirmPassword) {

        setError(
            "confirmPassword",
            "confirmError",
            "Please confirm your password."
        );

        valid = false;

    } else if (password !== confirmPassword) {

        setError(
            "confirmPassword",
            "confirmError",
            "Passwords do not match."
        );

        valid = false;
    }

    // Terms validation
    if (!$("acceptTerms").checked) {

        $("termsError").textContent =
            "Please accept the Terms of Service and Privacy Policy.";

        valid = false;
    }

    if (!valid) return;

    const submitButton = registerForm.querySelector(
        'button[type="submit"]'
    );

    if (submitButton) {
        submitButton.disabled = true;
    }

    showMessage("Creating your account...", "info");

    try {

        const response = await fetch(
            `${API_BASE_URL}/auth/register`,
            {
                method: "POST",

                headers: {
                    "Content-Type": "application/json"
                },

                body: JSON.stringify({
                    fullName: name,
                    email: email,
                    password: password
                })
            }
        );

        const responseText = await response.text();

        console.log("Registration HTTP Status:", response.status);
        console.log("Registration Response:", responseText);

        let data = {};

        if (responseText) {
            try {
                data = JSON.parse(responseText);
            } catch {
                data = { message: responseText };
            }
        }

        if (!response.ok) {

            if (response.status === 409) {
                throw new Error(
                    "This email is already registered. Please log in or use another email."
                );
            }

            if (response.status === 400) {
                throw new Error(
                    data.message ||
                    data.detail ||
                    "Invalid registration details."
                );
            }

            if (response.status === 403) {
                throw new Error(
                    "The backend rejected this request. Check Spring Security and CORS."
                );
            }

            if (response.status === 404) {
                throw new Error(
                    "Registration endpoint not found. Check the backend API URL."
                );
            }

            if (response.status >= 500) {
                throw new Error(
                    data.message ||
                    data.detail ||
                    "A server error occurred."
                );
            }

            throw new Error(
                data.message ||
                data.detail ||
                `Registration failed (HTTP ${response.status}).`
            );
        }

        showMessage(
            data.message ||
            "Account created successfully! Please log in.",
            "success"
        );

        registerForm.reset();
        updateStrength();

    } catch (error) {

        console.error("Registration error:", error);

        showMessage(
            error.message ||
            "Unable to connect to the backend server.",
            "error"
        );

    } finally {

        if (submitButton) {
            submitButton.disabled = false;
        }
    }
});

// =========================================================
// GOOGLE SIGN-UP
// =========================================================

async function handleGoogleCredential(googleResponse) {

    if (!$("acceptTerms").checked) {

        showMessage(
            "Please accept the Terms of Service and Privacy Policy before continuing.",
            "error"
        );

        return;
    }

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

        console.error("Google sign-up error:", error);

        showMessage(
            error.message ||
            "Google sign-up failed. Please try again.",
            "error"
        );
    }
}

// =========================================================
// GOOGLE IDENTITY SERVICES INITIALIZATION
// =========================================================

function initializeGoogleSignIn() {

    if (
        !window.google ||
        !window.google.accounts ||
        !window.google.accounts.id
    ) {

        showMessage(
            "Google sign-up could not be loaded. Please refresh the page.",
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
            text: "signup_with",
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
            "Unable to load Google sign-up. Check your internet connection.",
            "error"
        );
    };

    document.head.appendChild(script);
}

loadGoogleIdentityServices();

// =========================================================
// CLEAR FIELD ERRORS WHILE TYPING
// =========================================================

["fullName", "email", "password", "confirmPassword"].forEach((id) => {

    $(id).addEventListener("input", () => {

        const errorId = {
            fullName: "nameError",
            email: "emailError",
            password: "passwordError",
            confirmPassword: "confirmError"
        }[id];

        if ($(errorId).textContent) {
            setError(id, errorId, "");
        }
    });
});

// =========================================================
// CLEAR TERMS ERROR
// =========================================================

$("acceptTerms").addEventListener("change", () => {
    $("termsError").textContent = "";
});

// =========================================================
// END OF QUALITRACK REGISTRATION
// =========================================================
