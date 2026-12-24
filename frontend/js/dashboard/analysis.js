
export function initializeAnalysis() {

    // =====================================
    // DOM ELEMENTS
    // =====================================

    const tabs = document.querySelectorAll(".source-tab");

    const githubSource = document.getElementById("githubSource");
    const uploadSource = document.getElementById("uploadSource");

    const repositoryUrl = document.getElementById("repositoryUrl");
    const repositoryFile = document.getElementById("repositoryFile");

    const browseFileBtn = document.getElementById("browseFileBtn");
    const selectedFileName = document.getElementById("selectedFileName");
    const uploadArea = document.getElementById("uploadArea");
    const removeFileBtn = document.getElementById("removeFileBtn");

    const connectGithubBtn = document.getElementById("connectGithubBtn");
    const githubStatus = document.getElementById("githubStatus");

    const repositorySelection = document.getElementById("repositorySelection");
    const repositoryDropdown = document.getElementById("repositoryDropdown");

    const analyzeButton = document.getElementById("analyzeRepositoryBtn");
    const publicAnalysisConsent = document.getElementById(
    "publicAnalysisConsent"
);
    const message = document.getElementById("analysisMessage");

    // Repository preview
    const repositoryPreview = document.getElementById("repositoryPreview");

    const previewRepositoryName =
        document.getElementById("previewRepositoryName");

    const previewRepositoryOwner =
        document.getElementById("previewRepositoryOwner");

    const previewRepositorySource =
        document.getElementById("previewRepositorySource");

    const previewRepositoryLocation =
        document.getElementById("previewRepositoryLocation");

    const validationStatus =
        document.getElementById("validationStatus");

    // =====================================
    // CONFIGURATION
    // =====================================

    let selectedSource = "github";

    const MAX_FILE_SIZE = 1024 * 1024 * 1024;

    // =====================================
    // MESSAGE HANDLER
    // =====================================

    function showMessage(text, type) {

        if (!message) return;

        message.textContent = text;
        message.className = `analysis-message ${type}`;
    }

    function clearMessage() {

        if (!message) return;

        message.textContent = "";
        message.className = "analysis-message";
    }

    // =====================================
    // VALIDATION STATUS
    // =====================================

    function updateValidationStatus(text, type = "pending") {

        if (!validationStatus) return;

        const icons = {
            pending: "fa-clock",
            success: "fa-circle-check",
            error: "fa-circle-xmark"
        };

        validationStatus.className = `validation-status ${type}`;

        validationStatus.innerHTML = `
            <i class="fa-solid ${icons[type] || icons.pending}"></i>
            <span></span>
        `;

        validationStatus.querySelector("span").textContent = text;
    }

    // =====================================
    // REPOSITORY PREVIEW
    // =====================================

    function showRepositoryPreview(details) {

        if (!repositoryPreview) return;

        previewRepositoryName.textContent = details.name || "—";
        previewRepositoryOwner.textContent = details.owner || "—";
        previewRepositorySource.textContent = details.source || "—";
        previewRepositoryLocation.textContent = details.location || "—";

        repositoryPreview.hidden = false;
    }

    function hideRepositoryPreview() {

        if (repositoryPreview) {
            repositoryPreview.hidden = true;
        }

        updateValidationStatus("Awaiting validation");
    }

    // =====================================
    // SOURCE TAB SWITCHING
    // =====================================

    function switchSource(source) {

        selectedSource = source;

        tabs.forEach(tab => {
            const isActive = tab.dataset.source === source;

            tab.classList.toggle("active", isActive);
            tab.setAttribute("aria-pressed", String(isActive));
        });

        if (githubSource) {
            githubSource.classList.toggle("hidden", source !== "github");
            githubSource.style.display =
                source === "github" ? "block" : "none";
        }

        if (uploadSource) {
            uploadSource.classList.toggle("hidden", source !== "upload");
            uploadSource.style.display =
                source === "upload" ? "block" : "none";
        }

        clearMessage();
        hideRepositoryPreview();
    }

    // Initial source
    switchSource("github");

    tabs.forEach(tab => {

        tab.addEventListener("click", () => {

            switchSource(tab.dataset.source);

        });

    });

    // =====================================
    // GITHUB CONNECTION
    // FRONTEND PLACEHOLDER
    // =====================================

    connectGithubBtn?.addEventListener("click", () => {

        showMessage(
            "GitHub authorization will be available after backend integration.",
            "success"
        );

    });

    // =====================================
    // GITHUB URL VALIDATION
    // =====================================

    function getGitHubRepository(url) {

        try {

            const parsedUrl = new URL(url);

            if (
                parsedUrl.protocol !== "https:" ||
                parsedUrl.hostname !== "github.com" ||
                parsedUrl.username ||
                parsedUrl.password ||
                parsedUrl.search ||
                parsedUrl.hash
            ) {
                return null;
            }

            const parts = parsedUrl.pathname
                .split("/")
                .filter(Boolean);

            if (
                parts.length !== 2 ||
                parts.some(part =>
                    part === "." ||
                    part === ".." ||
                    part.includes("\\")
                )
            ) {
                return null;
            }

            return {
                owner: parts[0],
                name: parts[1].replace(/\.git$/i, ""),
                url: `https://github.com/${parts[0]}/${parts[1]}`
            };

        } catch {

            return null;

        }
    }

    // =====================================
    // GITHUB INPUT
    // =====================================

    repositoryUrl?.addEventListener("input", () => {

        clearMessage();
        hideRepositoryPreview();

    });

    repositoryDropdown?.addEventListener("change", () => {

        clearMessage();
        hideRepositoryPreview();

    });

    // =====================================
    // ZIP FILE RESET
    // =====================================

    function resetSelectedFile() {

        if (repositoryFile) {
            repositoryFile.value = "";
        }

        if (selectedFileName) {
            selectedFileName.textContent = "No file selected";
        }

        if (removeFileBtn) {
            removeFileBtn.hidden = true;
        }

        hideRepositoryPreview();
        clearMessage();
    }

    // =====================================
    // ZIP FILE VALIDATION
    // =====================================

    function validateZipFile(file) {

        if (!file) {
            return {
                valid: false,
                error: "Please select a ZIP file."
            };
        }

        if (!file.name.toLowerCase().endsWith(".zip")) {
            return {
                valid: false,
                error: "Invalid file format. Please select a ZIP file."
            };
        }

        if (file.size === 0) {
            return {
                valid: false,
                error: "The selected ZIP file is empty."
            };
        }

        if (file.size > MAX_FILE_SIZE) {
            return {
                valid: false,
                error: "File size exceeds the maximum 1 GB upload limit."
            };
        }

        return {
            valid: true
        };
    }

    // =====================================
    // HANDLE SELECTED ZIP FILE
    // =====================================

    function handleSelectedFile(file) {

        if (!file) return;

        const result = validateZipFile(file);

        if (!result.valid) {

            showMessage(result.error, "error");
            updateValidationStatus(result.error, "error");

            resetSelectedFile();

            return;
        }

        const fileSizeMB = (file.size / (1024 * 1024)).toFixed(2);

        selectedFileName.textContent =
            `${file.name} (${fileSizeMB} MB)`;

        if (removeFileBtn) {
            removeFileBtn.hidden = false;
        }

        clearMessage();

        showMessage(
            "ZIP file selected successfully. Ready for validation.",
            "success"
        );

        showRepositoryPreview({
            name: file.name.replace(/\.zip$/i, ""),
            owner: "Local Upload",
            source: "ZIP Upload",
            location: file.name
        });

        updateValidationStatus(
            "ZIP file selected. Click Validate Repository to continue.",
            "pending"
        );
    }

    // =====================================
    // ZIP FILE BROWSER
    // =====================================

    browseFileBtn?.addEventListener("click", () => {

        repositoryFile?.click();

    });

    repositoryFile?.addEventListener("change", () => {

        const file = repositoryFile.files?.[0];

        if (file) {
            handleSelectedFile(file);
        }

    });

    // =====================================
    // REMOVE SELECTED FILE
    // =====================================

    removeFileBtn?.addEventListener("click", () => {

        resetSelectedFile();

        showMessage(
            "Selected ZIP file removed.",
            "success"
        );

    });

    // =====================================
    // DRAG AND DROP
    // =====================================

    uploadArea?.addEventListener("dragover", event => {

        event.preventDefault();

        uploadArea.classList.add("drag-over");

    });

    uploadArea?.addEventListener("dragleave", event => {

        if (!uploadArea.contains(event.relatedTarget)) {
            uploadArea.classList.remove("drag-over");
        }

    });

    uploadArea?.addEventListener("drop", event => {

        event.preventDefault();

        uploadArea.classList.remove("drag-over");

        const file = event.dataTransfer?.files?.[0];

        if (!file) return;

        try {

            const transfer = new DataTransfer();

            transfer.items.add(file);

            repositoryFile.files = transfer.files;

            handleSelectedFile(file);

        } catch {

            showMessage(
                "Unable to attach the dropped file. Please use Browse Files.",
                "error"
            );

        }

    });

    // =====================================
    // ANALYZE / VALIDATE BUTTON
    // =====================================

   analyzeButton?.addEventListener("click", async () => {

    clearMessage();
    hideRepositoryPreview();

    // ---------------------------------
    // PUBLIC ANALYSIS CONSENT
    // ---------------------------------

    if (!publicAnalysisConsent?.checked) {

        showMessage(
            "Please read and accept the public analysis consent before continuing.",
            "error"
        );

        updateValidationStatus(
            "Public analysis consent is required.",
            "error"
        );

        publicAnalysisConsent?.focus();

        return;
    }

        // ---------------------------------
        // GITHUB SOURCE
        // ---------------------------------

        if (selectedSource === "github") {

            const selectedRepository = repositoryDropdown?.value;

            // Repository selected from connected account
            if (selectedRepository) {

                showMessage(
                    "Repository selected. GitHub account integration is not connected yet.",
                    "success"
                );

                updateValidationStatus(
                    "Repository selection received. Backend verification is pending.",
                    "pending"
                );

                return;
            }

            const url = repositoryUrl?.value.trim();

            if (!url) {

                showMessage(
                    "Please connect GitHub, select a repository, or enter a public repository URL.",
                    "error"
                );

                return;
            }

            const repository = getGitHubRepository(url);

            if (!repository) {

                showMessage(
                    "Enter a valid GitHub URL in this format: https://github.com/owner/repository",
                    "error"
                );

                updateValidationStatus(
                    "Invalid GitHub URL.",
                    "error"
                );

                return;
            }

            showRepositoryPreview({
                name: repository.name,
                owner: repository.owner,
                source: "GitHub",
                location: repository.url
            });

            try {

    updateValidationStatus(
        "Submitting repository...",
        "pending"
    );

    const response = await window.QualiTrackAPI.post(
        "/analysis",
        {
            projectName: repository.name,
            sourceType: "GITHUB",
            repositoryUrl: repository.url,
            publicAnalysisConsent: true
        }
    );

    showMessage(
        `Repository submitted successfully. Analysis ID: ${response.id}.`,
        "success"
    );

    updateValidationStatus(
        `Submission created. Current status: ${response.status}.`,
        "success"
    );

} catch (error) {

    showMessage(
        error.message || "Failed to submit repository.",
        "error"
    );

    updateValidationStatus(
        "Repository submission failed.",
        "error"
    );

}

return;
        }

        // ---------------------------------
        // ZIP UPLOAD SOURCE
        // ---------------------------------

        if (selectedSource === "upload") {

            const file = repositoryFile?.files?.[0];

            const result = validateZipFile(file);

            if (!result.valid) {

                showMessage(result.error, "error");

                updateValidationStatus(
                    result.error,
                    "error"
                );

                return;
            }

            showRepositoryPreview({
                name: file.name.replace(/\.zip$/i, ""),
                owner: "Local Upload",
                source: "ZIP Upload",
                location: file.name
            });

            showMessage(
                "ZIP file selection validated successfully. Archive contents have not yet been inspected.",
                "success"
            );

            updateValidationStatus(
                "File extension and size are valid. Backend archive inspection is pending.",
                "success"
            );

        }

    });

}
