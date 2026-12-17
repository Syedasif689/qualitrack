
export async function initializeRecommendations() {

    const page = document.querySelector(".recommendations-page");

    if (!page) {
        console.error("Recommendations page not found.");
        return;
    }

    const api = window.QualiTrackAPI;

    if (!api) {
        console.error("QualiTrackAPI is not available.");
        return;
    }

    const list = page.querySelector("#recommendationList");

    const totalElement = page.querySelector("#totalRecommendations");
    const highElement = page.querySelector("#highPriorityCount");
    const completedElement = page.querySelector("#completedCount");

    const filters = page.querySelectorAll(".recommendation-filter");

    let recommendations = [];
    let selectedPriority = "all";
    let analysisId = null;

    // -----------------------------------------------------
    // CATEGORY CLASSIFICATION
    // -----------------------------------------------------

    function getCategory(recommendation) {

        const text = (
            recommendation.title + " " +
            recommendation.description
        ).toLowerCase();

        if (
            text.includes("security") ||
            text.includes("vulnerabilit")
        ) {
            return {
                name: "Security",
                className: "security",
                icon: "fa-shield-halved"
            };
        }

        if (
            text.includes("bug") ||
            text.includes("reliability")
        ) {
            return {
                name: "Reliability",
                className: "reliability",
                icon: "fa-heart-pulse"
            };
        }

        if (
            text.includes("duplicat") ||
            text.includes("code smell") ||
            text.includes("maintain")
        ) {
            return {
                name: "Maintainability",
                className: "maintainability",
                icon: "fa-code"
            };
        }

        if (text.includes("coverage")) {
            return {
                name: "Code Quality",
                className: "quality",
                icon: "fa-vial"
            };
        }

        return {
            name: "Code Quality",
            className: "quality",
            icon: "fa-lightbulb"
        };
    }

    // -----------------------------------------------------
    // SUMMARY
    // -----------------------------------------------------

    function updateSummary() {

        totalElement.textContent = recommendations.length;

        const highPriority = recommendations.filter(item =>
            ["CRITICAL", "HIGH"].includes(item.severity) &&
            item.status !== "RESOLVED" &&
            item.status !== "DISMISSED"
        );

        const completed = recommendations.filter(item =>
            item.status === "RESOLVED"
        );

        highElement.textContent = highPriority.length;
        completedElement.textContent = completed.length;
    }

    // -----------------------------------------------------
    // FILTERING
    // -----------------------------------------------------

    function applyFilter() {

        const cards = list.querySelectorAll(".recommendation-card");

        cards.forEach(card => {

            const matches =
                selectedPriority === "all" ||
                card.dataset.priority === selectedPriority;

            card.style.display = matches ? "" : "none";
        });
    }

    filters.forEach(filter => {

        filter.addEventListener("click", () => {

            filters.forEach(button =>
                button.classList.remove("active")
            );

            filter.classList.add("active");

            selectedPriority = filter.dataset.filter;

            applyFilter();
        });
    });

    // -----------------------------------------------------
    // CREATE RECOMMENDATION CARD
    // -----------------------------------------------------

    function createRecommendationCard(item) {

        const card = document.createElement("article");

        const severity = (item.severity || "LOW").toLowerCase();
        const status = item.status || "OPEN";

        const category = getCategory(item);

        card.className = "recommendation-card";

        if (status === "RESOLVED") {
            card.classList.add("completed");
        }

        card.dataset.priority = severity;
        card.dataset.recommendationId = item.id;

        // Top section
        const top = document.createElement("div");
        top.className = "recommendation-card-top";

        const categoryBadge = document.createElement("span");

        categoryBadge.className =
            `recommendation-category ${category.className}`;

        const categoryIcon = document.createElement("i");
        categoryIcon.className = `fa-solid ${category.icon}`;

        categoryBadge.appendChild(categoryIcon);
        categoryBadge.append(" " + category.name);

        const priorityBadge = document.createElement("span");

        priorityBadge.className =
            `priority-badge ${severity}`;

        priorityBadge.textContent =
            severity.charAt(0).toUpperCase() +
            severity.slice(1) +
            " Priority";

        top.append(categoryBadge, priorityBadge);

        // Title
        const title = document.createElement("h3");
        title.textContent = item.title || "Quality improvement suggestion";

        // Description
        const description = document.createElement("p");
        description.textContent =
            item.description || "No description available.";

        // Suggested action
        const meta = document.createElement("div");
        meta.className = "recommendation-meta";

        const action = document.createElement("span");

        const actionIcon = document.createElement("i");
        actionIcon.className = "fa-solid fa-wrench";

        action.appendChild(actionIcon);
        action.append(
            " " + (item.suggestedAction || "Review this recommendation")
        );

        meta.appendChild(action);

        // Status button
        const button = document.createElement("button");

        button.className = "mark-completed";

        if (status === "RESOLVED") {

            button.innerHTML = `
                <i class="fa-solid fa-circle-check"></i>
                Completed
            `;

            button.disabled = true;

        } else if (status === "DISMISSED") {

            button.innerHTML = `
                <i class="fa-solid fa-ban"></i>
                Dismissed
            `;

            button.disabled = true;

        } else {

            button.innerHTML = `
                <i class="fa-regular fa-circle-check"></i>
                Mark as Completed
            `;

            button.addEventListener("click", () =>
                updateRecommendationStatus(item, button)
            );
        }

        card.append(
            top,
            title,
            description,
            meta,
            button
        );

        return card;
    }

    // -----------------------------------------------------
    // RENDER RECOMMENDATIONS
    // -----------------------------------------------------

    function renderRecommendations() {

        list.replaceChildren();

        if (recommendations.length === 0) {

            const empty = document.createElement("div");

            empty.className = "recommendation-empty";

            empty.textContent =
                "No recommendations found for this analysis.";

            list.appendChild(empty);

            updateSummary();

            return;
        }

        recommendations.forEach(item => {

            const card = createRecommendationCard(item);

            list.appendChild(card);
        });

        updateSummary();

        applyFilter();
    }

    // -----------------------------------------------------
    // UPDATE STATUS THROUGH BACKEND
    // -----------------------------------------------------

    async function updateRecommendationStatus(item, button) {

        const previousStatus = item.status;

        button.disabled = true;
        button.textContent = "Updating...";

        try {

            const updated = await api.patch(
                `/analysis/${analysisId}/recommendations/${item.id}/status`,
                {
                    status: "RESOLVED"
                }
            );

            item.status = updated.status;

            renderRecommendations();

            console.log("Recommendation status updated.");

        } catch (error) {

            console.error("Status update failed:", error);

            button.disabled = false;

            button.innerHTML = `
                <i class="fa-regular fa-circle-check"></i>
                Mark as Completed
            `;

            item.status = previousStatus;

            alert(error.message || "Unable to update recommendation.");
        }
    }

    // -----------------------------------------------------
    // LOAD LATEST COMPLETED ANALYSIS
    // -----------------------------------------------------

    async function loadRecommendations() {

        list.innerHTML = `
            <div class="recommendation-loading">
                <i class="fa-solid fa-spinner fa-spin"></i>
                Loading recommendations...
            </div>
        `;

        try {

            const analyses = await api.get("/analysis");
            console.log("Analyses received:", analyses);

            if (!Array.isArray(analyses) || analyses.length === 0) {

                list.textContent =
                    "No analyses found. Analyze a project first.";

                updateSummary();

                return;
            }

            const completedAnalyses = analyses.filter(
                analysis => analysis.status === "COMPLETED"
            );

            const selectedAnalysis =
                completedAnalyses[0] || analyses[0];

            analysisId = selectedAnalysis.id;

            if (selectedAnalysis.status !== "COMPLETED") {

                list.textContent =
                    "Your latest analysis is not completed yet. " +
                    "Complete an analysis to view its recommendations.";

                updateSummary();

                return;
            }

            recommendations = await api.get(
                `/analysis/${analysisId}/recommendations`
            );
            console.log("Selected Analysis ID:", analysisId);
console.log("Recommendations received:", recommendations);

            if (!Array.isArray(recommendations)) {
                throw new Error("Invalid recommendations response.");
            }

            renderRecommendations();

            console.log(
                "Recommendations loaded for analysis:",
                analysisId
            );

        } catch (error) {

            console.error("Failed to load recommendations:", error);

            list.textContent =
                error.message || "Unable to load recommendations.";

            recommendations = [];

            updateSummary();
        }
    }

    
    // -----------------------------------------------------
    // REGENERATE RECOMMENDATIONS
    // -----------------------------------------------------

    async function regenerateRecommendations() {

        const button = page.querySelector(
            "#regenerateRecommendationsBtn"
        );

        if (!analysisId) {
            alert("No completed analysis is available.");
            return;
        }

        button.disabled = true;

        try {

            // STEP 1: Synchronize latest SonarQube metrics

            button.innerHTML = `
                <i class="fa-solid fa-spinner fa-spin"></i>
                Syncing metrics...
            `;

            const syncedMetrics = await api.post(
                `/analysis/${analysisId}/sync-sonarqube`
            );

            if (!Array.isArray(syncedMetrics)) {
                throw new Error(
                    "Unable to synchronize SonarQube metrics."
                );
            }

            console.log(
                "SonarQube metrics synchronized:",
                syncedMetrics
            );


            // STEP 2: Generate recommendations

            button.innerHTML = `
                <i class="fa-solid fa-spinner fa-spin"></i>
                Generating...
            `;

            const updatedRecommendations = await api.post(
                `/analysis/${analysisId}/recommendations/generate`
            );

            if (!Array.isArray(updatedRecommendations)) {
                throw new Error(
                    "Invalid recommendations response."
                );
            }


            // STEP 3: Update frontend

            recommendations = updatedRecommendations;

            renderRecommendations();


            // STEP 4: Success message

            alert(
                "SonarQube metrics synchronized and recommendations updated successfully!"
            );

            console.log(
                "Updated recommendations:",
                recommendations
            );

        } catch (error) {

            console.error(
                "Recommendation regeneration failed:",
                error
            );

            alert(
                error.message ||
                "Unable to regenerate recommendations."
            );

        } finally {

            button.disabled = false;

            button.innerHTML = `
                <i class="fa-solid fa-arrows-rotate"></i>
                Regenerate
            `;
        }
    }



    // -----------------------------------------------------
    // INITIALIZE
    // -----------------------------------------------------
        const regenerateButton = page.querySelector(
        "#regenerateRecommendationsBtn"
    );

    regenerateButton.addEventListener(
        "click",
        regenerateRecommendations
    );

    await loadRecommendations();

    console.log("Recommendations initialized successfully.");
}
