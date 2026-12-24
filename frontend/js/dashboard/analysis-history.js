
// =========================================================
// QUALITRACK — ANALYSIS HISTORY
// API Integration, Search, Filters and Statistics
// =========================================================

export function initializeAnalysisHistory() {

    const historyPage = document.querySelector(".history-page");

    if (!historyPage) {
        console.error("Analysis History page not found.");
        return;
    }

    // DOM ELEMENTS
    const tableBody = historyPage.querySelector("#historyTableBody");
    const searchInput = historyPage.querySelector("#historySearch");
    const filterButtons = historyPage.querySelectorAll(".history-filter");
    const refreshButton = historyPage.querySelector("#refreshHistoryBtn");
    const retryButton = historyPage.querySelector("#historyRetryBtn");

    const totalElement = historyPage.querySelector("#historyTotal");
    const completedElement = historyPage.querySelector("#historyCompleted");
    const failedElement = historyPage.querySelector("#historyFailed");
    const inProgressElement = historyPage.querySelector("#historyInProgress");

    const resultCount = historyPage.querySelector("#historyResultCount");
    const emptyState = historyPage.querySelector("#historyEmpty");
    const errorState = historyPage.querySelector("#historyError");
    const errorMessage = historyPage.querySelector("#historyErrorMessage");
    const tableContainer = historyPage.querySelector(".history-table-container");

   // PAGE STATE
let analyses = [];
let activeFilter = "all";
let searchQuery = "";

let historyRefreshInterval = null;
let isLoadingHistory = false;
let isFirstLoad = true;

const HISTORY_REFRESH_INTERVAL = 5000;

    // =====================================================
    // SECURITY — ESCAPE HTML
    // =====================================================

    function escapeHTML(value) {

        return String(value ?? "").replace(/[&<>"']/g, character => ({
            "&": "&amp;",
            "<": "&lt;",
            ">": "&gt;",
            '"': "&quot;",
            "'": "&#039;"
        })[character]);
    }

    // =====================================================
    // NORMALIZE STATUS
    // =====================================================

    function normalizeStatus(status) {

        const value = String(status || "").toUpperCase();

        if (value === "COMPLETED") return "COMPLETED";
        if (value === "FAILED") return "FAILED";
        if (value === "PENDING") return "PENDING";

        if (
            value === "RUNNING" ||
            value === "PROCESSING" ||
            value === "IN_PROGRESS"
        ) {
            return "RUNNING";
        }

        return value || "UNKNOWN";
    }

    // =====================================================
    // FORMAT STATUS
    // =====================================================

    function getStatusHTML(status) {

        const normalized = normalizeStatus(status);

        const statusConfig = {
            COMPLETED: {
                icon: "fa-circle-check",
                label: "Completed",
                className: "completed"
            },
            FAILED: {
                icon: "fa-circle-xmark",
                label: "Failed",
                className: "failed"
            },
            PENDING: {
                icon: "fa-clock",
                label: "Pending",
                className: "pending"
            },
            RUNNING: {
                icon: "fa-spinner fa-spin",
                label: "Running",
                className: "running"
            }
        };

        const config = statusConfig[normalized] || {
            icon: "fa-circle-question",
            label: normalized,
            className: "pending"
        };

        return `
            <span class="history-status-badge ${config.className}">
                <i class="fa-solid ${config.icon}"></i>
                ${escapeHTML(config.label)}
            </span>
        `;
    }

    // =====================================================
    // FORMAT SOURCE
    // =====================================================

    function getSourceHTML(sourceType) {

        const source = String(sourceType || "").toUpperCase();

        if (source === "GITHUB") {
            return `
                <span class="history-source">
                    <i class="fa-brands fa-github"></i>
                    GitHub
                </span>
            `;
        }

        if (source === "ZIP") {
            return `
                <span class="history-source">
                    <i class="fa-solid fa-file-zipper"></i>
                    ZIP Upload
                </span>
            `;
        }

        return `
            <span class="history-source">
                <i class="fa-solid fa-folder"></i>
                ${escapeHTML(source || "Unknown")}
            </span>
        `;
    }

    // =====================================================
    // FORMAT DATE
    // =====================================================

    function formatDate(dateValue) {

        if (!dateValue) return "—";

        const date = new Date(dateValue);

        if (Number.isNaN(date.getTime())) {
            return "—";
        }

        return date.toLocaleString("en-IN", {
            day: "2-digit",
            month: "short",
            year: "numeric",
            hour: "2-digit",
            minute: "2-digit"
        });
    }

    // =====================================================
    // UPDATE SUMMARY STATISTICS
    // =====================================================

    function updateStatistics() {

        const total = analyses.length;

        const completed = analyses.filter(
            item => normalizeStatus(item.status) === "COMPLETED"
        ).length;

        const failed = analyses.filter(
            item => normalizeStatus(item.status) === "FAILED"
        ).length;

        const inProgress = analyses.filter(item => {

            const status = normalizeStatus(item.status);

            return status !== "COMPLETED" && status !== "FAILED";

        }).length;

        totalElement.textContent = total;
        completedElement.textContent = completed;
        failedElement.textContent = failed;
        inProgressElement.textContent = inProgress;
    }

    // =====================================================
    // FILTER AND SEARCH ANALYSES
    // =====================================================

    function getFilteredAnalyses() {

        return analyses.filter(item => {

            const status = normalizeStatus(item.status);

            const matchesFilter =
                activeFilter === "all" ||
                status === activeFilter;

            const searchableText = [
                item.projectName,
                item.repositoryUrl,
                item.language,
                item.sourceType,
                item.id
            ].join(" ").toLowerCase();

            const matchesSearch =
                searchableText.includes(searchQuery);

            return matchesFilter && matchesSearch;

        });
    }

    // =====================================================
    // RENDER TABLE
    // =====================================================

    function renderHistory() {

        const filteredAnalyses = getFilteredAnalyses();

        tableBody.innerHTML = "";

        if (filteredAnalyses.length === 0) {

            tableContainer.hidden = true;
            emptyState.hidden = false;

            const heading = emptyState.querySelector("h3");
            const description = emptyState.querySelector("p");

            if (analyses.length === 0) {

                heading.textContent = "No Analysis Records Found";

                description.textContent =
                    "Your repository analysis history will appear here after you submit your first analysis.";

            } else {

                heading.textContent = "No Matching Analyses";

                description.textContent =
                    "Try changing your search or selecting another status filter.";
            }

            resultCount.textContent = "0 records found";

            return;
        }

        tableContainer.hidden = false;
        emptyState.hidden = true;

        filteredAnalyses.forEach(item => {

            const row = document.createElement("tr");

            const projectName =
                escapeHTML(item.projectName || "Unnamed Project");

            const projectId =
                escapeHTML(item.id);

            const language =
                escapeHTML(item.language || "Not detected");

            const submittedDate =
                formatDate(item.createdAt);

            row.innerHTML = `
                <td>
                    <span class="history-project-name"
                          title="${projectName}">
                        ${projectName}
                    </span>

                    <span class="history-project-id">
                        Analysis #${projectId}
                    </span>
                </td>

                <td>
                    ${getSourceHTML(item.sourceType)}
                </td>

                <td>
                    <span class="history-language">
                        ${language}
                    </span>
                </td>

                <td>
                    ${getStatusHTML(item.status)}
                </td>

                <td>
                    <span class="history-date">
                        ${escapeHTML(submittedDate)}
                    </span>
                </td>

                <td>
                    <div class="history-actions">

                        <button
                            class="history-action-btn"
                            data-action="view"
                            data-id="${projectId}"
                            title="View analysis details"
                            aria-label="View analysis ${projectId}">
                            <i class="fa-solid fa-eye"></i>
                        </button>

                    </div>
                </td>
            `;

            tableBody.appendChild(row);

        });

        resultCount.textContent =
            `Showing ${filteredAnalyses.length} of ${analyses.length} analyses`;
    }

    // =====================================================
    // LOAD ANALYSIS HISTORY
    // =====================================================

    async function loadHistory(showLoading = false) {

    // Prevent overlapping API requests.
    if (isLoadingHistory) return;

    isLoadingHistory = true;

    if (isFirstLoad && showLoading) {

        tableContainer.hidden = false;
        emptyState.hidden = true;
        errorState.hidden = true;

        tableBody.innerHTML = `
            <tr>
                <td colspan="6" class="history-loading">
                    <i class="fa-solid fa-spinner fa-spin"></i>
                    Loading analysis history...
                </td>
            </tr>
        `;
    }

    try {

        const response =
            await window.QualiTrackAPI.get("/analysis");

        if (!Array.isArray(response)) {
            throw new Error("Invalid analysis history response.");
        }

        analyses = response;

        updateStatistics();
        renderHistory();

        isFirstLoad = false;

        console.log(
            `Analysis History updated: ${analyses.length} records`
        );

    } catch (error) {

        console.error("Analysis History loading failed:", error);

        // Show the error screen only when the initial load fails.
        if (isFirstLoad) {

            tableContainer.hidden = true;
            emptyState.hidden = true;
            errorState.hidden = false;

            errorMessage.textContent =
                error.message || "Unable to load analysis history.";

            resultCount.textContent = "Unable to load records";
        }

    } finally {

        isLoadingHistory = false;
    }
}

    // =====================================================
    // FILTER BUTTON EVENTS
    // =====================================================

    filterButtons.forEach(button => {

        button.addEventListener("click", () => {

            filterButtons.forEach(item => {
                item.classList.remove("active");
            });

            button.classList.add("active");

            activeFilter = button.dataset.filter;

            renderHistory();
        });
    });

    // =====================================================
    // SEARCH EVENT
    // =====================================================

    searchInput.addEventListener("input", () => {

        searchQuery = searchInput.value.trim().toLowerCase();

        renderHistory();
    });

    // =====================================================
    // REFRESH EVENT
    // =====================================================

    refreshButton.addEventListener("click", () => loadHistory(true));

retryButton.addEventListener("click", () => loadHistory(true));

    // =====================================================
    // VIEW ANALYSIS DETAILS
    // =====================================================

    tableBody.addEventListener("click", async event => {

        const button = event.target.closest(
            '[data-action="view"]'
        );

        if (!button) return;

        const analysisId = button.dataset.id;

        try {

            button.disabled = true;

            const analysis = await window.QualiTrackAPI.get(
                `/analysis/${encodeURIComponent(analysisId)}`
            );

            const details = [
                `Analysis ID: ${analysis.id}`,
                `Project: ${analysis.projectName || "—"}`,
                `Source: ${analysis.sourceType || "—"}`,
                `Language: ${analysis.language || "Not detected"}`,
                `Status: ${analysis.status || "—"}`,
                `Repository: ${analysis.repositoryUrl || "—"}`,
                `Submitted: ${formatDate(analysis.createdAt)}`,
                `Completed: ${formatDate(analysis.completedAt)}`
            ].join("\n");

            window.alert(details);

        } catch (error) {

            console.error("Unable to retrieve analysis details:", error);

            window.alert(
                error.message || "Unable to retrieve analysis details."
            );

        } finally {

            button.disabled = false;
        }
    });

   // =====================================================
// AUTOMATIC HISTORY UPDATES
// =====================================================

// Initial API request.
loadHistory(true);

// Refresh records every 5 seconds.
if (historyRefreshInterval) {
    clearInterval(historyRefreshInterval);
}

historyRefreshInterval = setInterval(() => {

    // Stop polling when the user leaves the History page.
    if (!historyPage.isConnected) {
        clearInterval(historyRefreshInterval);
        historyRefreshInterval = null;
        return;
    }

    loadHistory(false);

}, HISTORY_REFRESH_INTERVAL);

console.log("Analysis History initialized successfully.");
}
