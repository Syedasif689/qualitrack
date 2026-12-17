
// =========================================================
// QUALITRACK API SERVICE
// Centralized backend communication
// =========================================================

const API_BASE_URL =
    window.location.hostname === "localhost" ||
    window.location.hostname === "127.0.0.1"
        ? "http://localhost:8080/api"
        : "https://qualitrack-n0ku.onrender.com/api";
// =========================================================
// GET AUTHENTICATION TOKEN
// =========================================================

function getAuthToken() {

    return (
        localStorage.getItem("qualitrackToken") ||
        sessionStorage.getItem("qualitrackToken")
    );
}

// =========================================================
// CLEAR AUTHENTICATION SESSION
// =========================================================

function clearAuthSession() {

    localStorage.removeItem("qualitrackToken");
    localStorage.removeItem("qualitrackUser");

    sessionStorage.removeItem("qualitrackToken");
    sessionStorage.removeItem("qualitrackUser");
}

// =========================================================
// API REQUEST HANDLER
// =========================================================

async function apiRequest(endpoint, options = {}) {

    const token = getAuthToken();

    const headers = {
        ...(options.headers || {})
    };

    // Add JSON content type when sending a JSON body.
    if (
        options.body &&
        !(options.body instanceof FormData) &&
        !headers["Content-Type"]
    ) {
        headers["Content-Type"] = "application/json";
    }

    // Add JWT for authenticated requests.
    if (token) {
        headers["Authorization"] = `Bearer ${token}`;
    }

    const response = await fetch(
        `${API_BASE_URL}${endpoint}`,
        {
            ...options,
            headers
        }
    );

    // Handle expired or invalid sessions.
    if (
        (response.status === 401 || response.status === 403) &&
        token &&
        !endpoint.startsWith("/auth/")
    ) {

        clearAuthSession();

        window.location.replace("login.html");

        throw new Error("Your session has expired. Please log in again.");
    }

    // Safely parse the response.
    const contentType = response.headers.get("content-type") || "";

    let data = null;

    if (contentType.includes("application/json")) {
        data = await response.json();
    } else {
        data = await response.text();
    }

    if (!response.ok) {

        const message =
            data?.message ||
            data?.detail ||
            data?.error ||
            `Request failed with status ${response.status}`;

        throw new Error(message);
    }

    return data;
}

// =========================================================
// API METHODS
// =========================================================

const QualiTrackAPI = {

    get(endpoint) {
        return apiRequest(endpoint, {
            method: "GET"
        });
    },

    post(endpoint, body) {
        return apiRequest(endpoint, {
            method: "POST",
            body: body instanceof FormData
                ? body
                : JSON.stringify(body)
        });
    },

    put(endpoint, body) {
        return apiRequest(endpoint, {
            method: "PUT",
            body: body instanceof FormData
                ? body
                : JSON.stringify(body)
        });
    },

    patch(endpoint, body) {
        return apiRequest(endpoint, {
            method: "PATCH",
            body: JSON.stringify(body)
        });
    },

    delete(endpoint) {
        return apiRequest(endpoint, {
            method: "DELETE"
        });
    }

};

window.QualiTrackAPI = QualiTrackAPI;
// =========================================================
// END OF QUALITRACK API SERVICE
// =========================================================
