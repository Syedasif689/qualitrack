
const API_BASE_URL =
    window.location.hostname === "localhost" ||
    window.location.hostname === "127.0.0.1"
        ? "http://localhost:8080/api"
        : "https://qualitrack-n0ku.onrender.com/api";

const SETTINGS_KEYS = {
    theme: "qualitrackTheme",
    deleteConfirmation: "qualitrackDeleteConfirmation"
};

// Read the logged-in user from browser storage.
function getLoggedInUser() {
    try {
        const storedUser =
            localStorage.getItem("qualitrackUser") ||
            sessionStorage.getItem("qualitrackUser");

        if (!storedUser) {
            return null;
        }

        return JSON.parse(storedUser);
    } catch (error) {
        console.error("Unable to read user information:", error);
        return null;
    }
}

// Display messages inside Settings.
function showMessage(elementId, message, type = "info") {
    const element = document.getElementById(elementId);

    if (!element) return;

    element.textContent = message;
    element.className = `settings-message ${type}`;
    element.hidden = false;
}

// Hide a message.
function hideMessage(elementId) {
    const element = document.getElementById(elementId);

    if (element) {
        element.hidden = true;
        element.textContent = "";
    }
}

// Generate initials for the profile avatar.
function getInitials(name) {
    if (!name) return "U";

    return name
        .trim()
        .split(/\s+/)
        .slice(0, 2)
        .map(part => part.charAt(0).toUpperCase())
        .join("");
}

// Load profile information.
function loadProfile() {
    const user = getLoggedInUser();

    const displayName = document.getElementById("settingsDisplayName");
    const fullNameInput = document.getElementById("settingsFullName");
    const email = document.getElementById("settingsEmail");
    const emailReadonly = document.getElementById("settingsEmailReadonly");
    const avatar = document.getElementById("settingsAvatar");

    if (!user) {
        if (displayName) displayName.textContent = "User";
        if (email) email.textContent = "Not available";
        if (avatar) avatar.textContent = "U";

        return;
    }

    const name = user.fullName || user.name || "User";
    const userEmail = user.email || "Not available";

    if (displayName) {
        displayName.textContent = name;
    }

    if (fullNameInput) {
        fullNameInput.value = name;
    }

    if (email) {
        email.textContent = userEmail;
    }

    if (emailReadonly) {
        emailReadonly.value = userEmail;
    }

    if (avatar) {
        avatar.textContent = getInitials(name);
    }
}

// Profile form.
function initializeProfileForm() {
    const form = document.getElementById("profileForm");

    if (!form) return;

    form.addEventListener("submit", event => {
        event.preventDefault();

        hideMessage("profileMessage");

        const nameInput =
            document.getElementById("settingsFullName");

        const newName = nameInput?.value.trim();

        if (!newName) {
            showMessage(
                "profileMessage",
                "Please enter your display name.",
                "error"
            );
            return;
        }

        if (newName.length < 2) {
            showMessage(
                "profileMessage",
                "Display name must contain at least 2 characters.",
                "error"
            );
            return;
        }

        showMessage(
            "profileMessage",
            "Profile update is not connected yet. The backend profile-update API needs to be implemented.",
            "info"
        );
    });
}

// Load repository information.
// Real records will be loaded after the backend API is implemented.
function loadRepositories() {
    const repositoryList =
        document.getElementById("repositoryList");

    const totalCount =
        document.getElementById("totalRepositories");

    const analysedCount =
        document.getElementById("analysedRepositories");

    const deleteAllButton =
        document.getElementById("deleteAllAnalysesBtn");

    if (totalCount) {
        totalCount.textContent = "—";
    }

    if (analysedCount) {
        analysedCount.textContent = "—";
    }

    if (deleteAllButton) {
        deleteAllButton.disabled = true;
    }

    if (repositoryList) {
        repositoryList.innerHTML = `
            <div class="repository-empty-state">
                <div class="empty-icon">📁</div>
                <h3>No repository records available</h3>
                <p>
                    Repository history will appear here after
                    the analysis history API is connected.
                </p>
            </div>
        `;
    }

    showMessage(
        "repositoryMessage",
        "Repository management is waiting for the backend analysis-history API.",
        "info"
    );
}

// Individual analysis deletion modal.
function initializeDeleteModal() {
    const modal =
        document.getElementById("deleteAnalysisModal");

    const input =
        document.getElementById("deleteConfirmationInput");

    const confirmButton =
        document.getElementById("confirmDeleteBtn");

    const closeButton =
        document.getElementById("closeDeleteModal");

    const cancelButton =
        document.getElementById("cancelDeleteBtn");

    const requiredSentence =
        document.getElementById("deleteConfirmationSentence");

    if (!modal) return;

    let selectedAnalysisId = null;

    function closeModal() {
        modal.hidden = true;

        if (input) {
            input.value = "";
        }

        if (confirmButton) {
            confirmButton.disabled = true;
        }

        hideMessage("deleteModalMessage");
        selectedAnalysisId = null;
    }

    function openModal(analysisId) {
        selectedAnalysisId = analysisId;

        if (requiredSentence) {
            requiredSentence.textContent =
                "DELETE THIS ANALYSIS";
        }

        if (input) {
            input.value = "";
        }

        if (confirmButton) {
            confirmButton.disabled = true;
        }

        hideMessage("deleteModalMessage");
        modal.hidden = false;
    }

    // Listen for delete buttons created dynamically.
    document.addEventListener("click", event => {
        const deleteButton =
            event.target.closest("[data-action='delete-analysis']");

        if (!deleteButton) return;

        const analysisId = deleteButton.dataset.analysisId;

        if (!analysisId) return;

        openModal(analysisId);
    });

    // Enable confirmation only when the exact phrase is entered.
    input?.addEventListener("input", () => {
        const requiredText =
            requiredSentence?.textContent.trim() ||
            "DELETE THIS ANALYSIS";

        const matches =
            input.value.trim() === requiredText;

        if (confirmButton) {
            confirmButton.disabled = !matches;
        }
    });

    confirmButton?.addEventListener("click", () => {
        if (!selectedAnalysisId) return;

        showMessage(
            "deleteModalMessage",
            "Deletion is not available yet. A secure backend API is required to delete this analysis.",
            "info"
        );

        // No record is deleted until the backend endpoint exists.
    });

    closeButton?.addEventListener("click", closeModal);
    cancelButton?.addEventListener("click", closeModal);

    modal.addEventListener("click", event => {
        if (event.target === modal) {
            closeModal();
        }
    });
}

// Password form.
function initializePasswordForm() {
    const form = document.getElementById("passwordForm");

    if (!form) return;

    form.addEventListener("submit", event => {
        event.preventDefault();

        hideMessage("passwordMessage");

        const currentPassword =
            document.getElementById("currentPassword")?.value;

        const newPassword =
            document.getElementById("newPassword")?.value;

        const confirmPassword =
            document.getElementById("confirmPassword")?.value;

        if (!currentPassword || !newPassword || !confirmPassword) {
            showMessage(
                "passwordMessage",
                "Please complete all password fields.",
                "error"
            );
            return;
        }

        if (newPassword.length < 8) {
            showMessage(
                "passwordMessage",
                "New password must contain at least 8 characters.",
                "error"
            );
            return;
        }

        if (currentPassword === newPassword) {
            showMessage(
                "passwordMessage",
                "Your new password must be different from your current password.",
                "error"
            );
            return;
        }

        if (newPassword !== confirmPassword) {
            showMessage(
                "passwordMessage",
                "New password and confirm password do not match.",
                "error"
            );
            return;
        }

        showMessage(
            "passwordMessage",
            "Password validation successful. Password changing requires the backend password-update API.",
            "info"
        );
    });
}

// Apply the selected theme.
function applyTheme(preference) {
    let actualTheme = preference;

    if (preference === "system") {
        const prefersDark =
            window.matchMedia &&
            window.matchMedia("(prefers-color-scheme: dark)").matches;

        actualTheme = prefersDark ? "dark" : "light";
    }

    document.documentElement.dataset.theme = actualTheme;
}

// Theme and deletion preferences.
function initializePreferences() {
    const themeSelect =
        document.getElementById("themePreference");

    const deleteConfirmation =
        document.getElementById("deleteConfirmationPreference");

    if (!themeSelect || !deleteConfirmation) return;

    const savedTheme =
        localStorage.getItem(SETTINGS_KEYS.theme) || "dark";

    const savedConfirmation =
        localStorage.getItem(SETTINGS_KEYS.deleteConfirmation);

    themeSelect.value = savedTheme;

    deleteConfirmation.checked =
        savedConfirmation === null
            ? true
            : savedConfirmation === "true";

    applyTheme(savedTheme);

    themeSelect.addEventListener("change", () => {
        const selectedTheme = themeSelect.value;

        localStorage.setItem(
            SETTINGS_KEYS.theme,
            selectedTheme
        );

        applyTheme(selectedTheme);

        showMessage(
            "preferencesMessage",
            "Theme preference saved.",
            "success"
        );
    });

    deleteConfirmation.addEventListener("change", () => {
        localStorage.setItem(
            SETTINGS_KEYS.deleteConfirmation,
            String(deleteConfirmation.checked)
        );

        showMessage(
            "preferencesMessage",
            "Deletion confirmation preference saved.",
            "success"
        );
    });
}

// Main Settings initializer.
export function initializeSettings() {
    loadProfile();
    initializeProfileForm();
    loadRepositories();
    initializeDeleteModal();
    initializePasswordForm();
    initializePreferences();

    console.log("QualiTrack Settings initialized.");
}
