// JobHub frontend script (shared by all pages)

// ================= CUSTOM JOBHUB POPUP =================

const popupHTML = `
    <div id="jobhubPopupOverlay" class="jobhub-popup-overlay">

        <div class="jobhub-popup">

            <div id="jobhubPopupIcon" class="jobhub-popup-icon">
                ✓
            </div>

            <h2 id="jobhubPopupTitle">
                Success
            </h2>

            <p id="jobhubPopupMessage">
                Operation completed successfully.
            </p>

            <button id="jobhubPopupButton">
                OK
            </button>

        </div>

    </div>
`;

document.body.insertAdjacentHTML("beforeend", popupHTML);


function showJobHubPopup(message) {

    const overlay =
        document.getElementById("jobhubPopupOverlay");

    const title =
        document.getElementById("jobhubPopupTitle");

    const popupMessage =
        document.getElementById("jobhubPopupMessage");

    const icon =
        document.getElementById("jobhubPopupIcon");

    popupMessage.textContent = message;

    // Success messages
    if (
    message.toLowerCase().includes("successful") ||
    message.toLowerCase().includes("successfully") ||
    message.toLowerCase().includes("welcome") ||
    message.toLowerCase().includes("submitted") ||
    message.toLowerCase().includes("posted") ||
    message.toLowerCase().includes("searching for")
) {

        title.textContent = "Success!";
        icon.textContent = "✓";
        icon.className =
            "jobhub-popup-icon success";

    }

    // Error messages
    else {

        title.textContent = "Oops!";
        icon.textContent = "!";
        icon.className =
            "jobhub-popup-icon error";
    }

    overlay.classList.add("show");
}


function closeJobHubPopup() {

    const overlay =
        document.getElementById("jobhubPopupOverlay");

    overlay.classList.remove("show");
}


document.getElementById("jobhubPopupButton")
    .addEventListener("click", closeJobHubPopup);


// Replace browser alert()
window.alert = function(message) {

    showJobHubPopup(message);

};

// ================= API HELPERS =================

// Change this (or set window.JOBHUB_API_BASE before loading script.js)
// if the Spring Boot backend does not run on http://localhost:8080
const API_BASE = (window.JOBHUB_API_BASE || "http://localhost:8080") + "/api";


// Escape text before it is placed inside innerHTML (prevents HTML/script injection)
function escapeHtml(value) {

    return String(value === null || value === undefined ? "" : value)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}


function formatSalary(value) {

    const number = Number(value);

    return isNaN(number)
        ? escapeHtml(value)
        : number.toLocaleString("en-IN");
}


function getLoggedInUser() {

    try {
        return JSON.parse(localStorage.getItem("loggedInUser"));
    } catch (error) {
        return null;
    }
}


function clearSession() {

    localStorage.removeItem("loggedInUser");
}


// fetch() wrapper: adds the JSON header and, when logged in,
// the session token ("Authorization: Bearer <token>")
async function apiFetch(path, options) {

    const settings = Object.assign({}, options);

    settings.headers = Object.assign({}, settings.headers);

    if (settings.body && !settings.headers["Content-Type"]) {
        settings.headers["Content-Type"] = "application/json";
    }

    const user = getLoggedInUser();

    if (user && user.token) {
        settings.headers["Authorization"] = "Bearer " + user.token;
    }

    return fetch(API_BASE + path, settings);
}


// Read the error message sent by the backend ({ "message": "...", "errors": {...} })
async function readError(response, fallback) {

    try {

        const data = await response.json();

        if (data && data.message) {
            return data.message;
        }

    } catch (error) {
        // body was not JSON
    }

    return fallback;
}


// A 401 means the session is missing/expired: go back to the login page
function handleSessionExpired(response) {

    if (response.status === 401 && getLoggedInUser()) {

        clearSession();

        alert("Your session has expired. Please login again.");

        setTimeout(function() {
            window.location.href = "login.html";
        }, 1200);

        return true;
    }

    return false;
}


// ================= PAGE ACCESS (convenience only) =================
// The server enforces roles. This only sends visitors to the right page.

(function guardPages() {

    const page = window.location.pathname.split("/").pop();

    const required = {
        "jobseeker-dashboard.html": "jobseeker",
        "my-applications.html": "jobseeker",
        "recruiter-dashboard.html": "recruiter",
        "post-job.html": "recruiter",
        "applicants.html": "recruiter",
        "profile.html": "any"
    };

    if (!(page in required)) {
        return;
    }

    const user = getLoggedInUser();

    if (!user || !user.token) {
        clearSession();
        window.location.replace("login.html");
        return;
    }

    if (required[page] !== "any" && user.role !== required[page]) {

        window.location.replace(
            user.role === "recruiter"
                ? "recruiter-dashboard.html"
                : "jobseeker-dashboard.html"
        );
    }
})();


// ================= SEARCH (HOME PAGE) =================

// Get search button
const searchButton = document.querySelector(".search-box button");

// Check if search button exists
if (searchButton) {

    const jobInput = document.querySelectorAll(".search-box input")[0];
    const locationInput = document.querySelectorAll(".search-box input")[1];

    // When Search Jobs button is clicked
    searchButton.addEventListener("click", function () {

        const job = jobInput.value.trim();
        const location = locationInput.value.trim();

        if (job === "" && location === "") {
            alert("Please enter a job title or location.");
            return;
        }

        // Open the jobs page with the search already applied
        const params = new URLSearchParams();

        if (job) { params.set("keyword", job); }
        if (location) { params.set("location", location); }

        window.location.href = "jobs.html?" + params.toString();

    });
}

// ================= FEATURED JOBS (HOME PAGE) =================
// Shows the 3 newest jobs from the backend (GET /api/jobs is newest first).

const featuredJobs = document.getElementById("featuredJobs");

if (featuredJobs) {

    (async function loadFeaturedJobs() {

        try {

            const response = await apiFetch("/jobs");

            if (!response.ok) {
                throw new Error("Request failed");
            }

            const jobs = (await response.json()).slice(0, 3);

            if (jobs.length === 0) {
                featuredJobs.innerHTML =
                    '<p class="section-text">No jobs have been posted yet. Check back soon!</p>';
                return;
            }

            featuredJobs.innerHTML = jobs.map(function(job) {
                return `
                    <div class="job-card">
                        <h3>${escapeHtml(job.title)}</h3>
                        <p>${escapeHtml(job.company)}</p>
                        <p>📍 ${escapeHtml(job.location)}</p>
                        <p>💰 ₹${formatSalary(job.salary)}</p>
                        <button onclick="window.location.href='jobs.html'">View Job</button>
                    </div>
                `;
            }).join("");

        } catch (error) {

            console.error(error);

            featuredJobs.innerHTML =
                '<p class="section-text">Unable to load jobs right now.</p>';
        }
    })();
}


// ================= REGISTER FORM =================

const registerForm = document.getElementById("registerForm");

if (registerForm) {

    registerForm.addEventListener("submit", async function(event) {

        event.preventDefault();

        const name = document.getElementById("name").value.trim();

        const email = document.getElementById("registerEmail").value.trim();

        const password =
            document.getElementById("registerPassword").value;

        const confirmPassword =
            document.getElementById("confirmPassword").value;

        const role =
            document.getElementById("registerRole").value;


        // Check name
        if (name === "") {
            alert("Please enter your name.");
            return;
        }


        // Check password length
        if (password.length < 6) {
            alert("Password must contain at least 6 characters.");
            return;
        }


        // Check password match
        if (password !== confirmPassword) {
            alert("Passwords do not match.");
            return;
        }


        // Send data to Java backend
        try {

            const response = await apiFetch("/users/register", {
                method: "POST",

                body: JSON.stringify({
                    name: name,
                    email: email,
                    password: password,
                    role: role
                })
            });


            if (response.ok) {

                alert("Registration successful!");

                registerForm.reset();

            } else {

                alert(await readError(response, "Registration failed."));

            }

        } catch (error) {

            console.error(error);

            alert("Cannot connect to the Java backend.");

        }

    });

}


// ================= LOGIN FORM =================

const loginForm = document.getElementById("loginForm");

if (loginForm) {

    loginForm.addEventListener("submit", async function(event) {

        event.preventDefault();

        const email =
            document.getElementById("email").value.trim();

        const password =
            document.getElementById("password").value;

        const role =
            document.getElementById("role").value;

        // Check email
        if (email === "") {
            alert("Please enter your email.");
            return;
        }


        // Check password
        if (password === "") {
            alert("Please enter your password.");
            return;
        }


        // Send login data to Java backend
        try {

            const response = await apiFetch("/users/login", {
                method: "POST",

                body: JSON.stringify({
                    email: email,
                    password: password,
                    role: role
                })
            });


            if (response.ok) {

                // { userId, name, email, role, token }
                const user = await response.json();

                localStorage.setItem("loggedInUser", JSON.stringify(user));

                alert("Login successful! Welcome " + user.name);

                if (user.role === "recruiter") {

                    window.location.href = "recruiter-dashboard.html";

                } else {

                    window.location.href = "jobseeker-dashboard.html";

                }

            } else {

                alert(await readError(response, "Login failed."));

            }

        } catch (error) {

            console.error(error);

            alert("Cannot connect to the Java backend.");

        }

    });

}


// ================= JOB SEARCH =================

const jobsContainer = document.getElementById("jobsContainer");
const searchJobsButton = document.getElementById("searchJobsButton");
const sortSalaryButton =
    document.getElementById("sortSalaryButton");

if (jobsContainer) {

    // Load jobs from the backend. Filters come from the two search boxes;
    // sortBySalary=true uses /api/jobs/sort-by-salary (highest salary first).
    async function loadJobs(sortBySalary) {

        const keyword =
            document.getElementById("jobSearch").value.trim();

        const location =
            document.getElementById("locationSearch").value.trim();

        const params = new URLSearchParams();

        if (keyword) { params.set("keyword", keyword); }
        if (location) { params.set("location", location); }

        let path = "/jobs";

        if (sortBySalary) {
            path = "/jobs/sort-by-salary";
        } else if (keyword || location) {
            path = "/jobs/search";
        }

        const query = params.toString();

        try {

            const response = await apiFetch(
                path + (query ? "?" + query : "")
            );

            if (!response.ok) {
                throw new Error(await readError(response, "Request failed"));
            }

            displayJobs(await response.json());

        } catch (error) {

            console.error(error);

            jobsContainer.innerHTML =
                "<p>Unable to load jobs.</p>";
        }
    }


    function displayJobs(jobs) {

        jobsContainer.innerHTML = "";

        // The details box lives inside a card; keep it out of the list
        const detailsBox = document.getElementById("jobDetailsContainer");

        if (detailsBox) {
            detailsBox.innerHTML = "";
            jobsContainer.parentNode.appendChild(detailsBox);
        }

        if (jobs.length === 0) {

            jobsContainer.innerHTML =
                "<p>No jobs found.</p>";

            return;
        }

        jobs.forEach(function(job) {

            const jobCard = document.createElement("div");

            jobCard.className = "job-card";

            jobCard.innerHTML = `
                <h2>${escapeHtml(job.title)}</h2>

                <p class="job-company">
                    🏢 ${escapeHtml(job.company)}
                </p>

                <p>
                    📍 ${escapeHtml(job.location)}
                </p>

                <p>
                    💼 Experience: ${escapeHtml(job.experience)}
                </p>

                <p class="job-salary">
                    💰 Salary: ₹${formatSalary(job.salary)}
                </p>

                <p>
                    ${escapeHtml(job.description)}
                </p>

<button onclick="showJobDetails(${Number(job.jobId)}, this)">
    View Details
</button>
            `;

            jobsContainer.appendChild(jobCard);
        });
    }


    // Search button
    if (searchJobsButton) {

        searchJobsButton.addEventListener("click", function() {
            loadJobs(false);
        });
    }


    // Sort jobs by salary (keeps the current search filters)
    if (sortSalaryButton) {

        sortSalaryButton.addEventListener("click", function() {
            loadJobs(true);
        });
    }


    // Pressing Enter in a search box searches too
    ["jobSearch", "locationSearch"].forEach(function(id) {

        document.getElementById(id).addEventListener("keydown", function(event) {

            if (event.key === "Enter") {
                loadJobs(false);
            }
        });
    });


    // Coming from the home page search: /jobs.html?keyword=java&location=noida
    const queryParams = new URLSearchParams(window.location.search);

    document.getElementById("jobSearch").value =
        queryParams.get("keyword") || "";

    document.getElementById("locationSearch").value =
        queryParams.get("location") || "";

    loadJobs(false);
}


// ================= JOB DETAILS =================

async function showJobDetails(jobId, button) {

    try {

        const response = await apiFetch("/jobs/" + jobId);

        if (!response.ok) {
            throw new Error(await readError(response, "Job not found"));
        }

        const job = await response.json();

        const detailsContainer =
            document.getElementById("jobDetailsContainer");


        // Selected job card
        const selectedCard =
            button.closest(".job-card");


        // Move details container
        // just below the selected job card
        selectedCard.appendChild(detailsContainer);


        // Show job details
        detailsContainer.innerHTML = `

            <div class="job-details-card">

                <h2>${escapeHtml(job.title)}</h2>

                <h3>🏢 ${escapeHtml(job.company)}</h3>


                <div class="job-details-info">

                    <div class="job-info-box">

                        <strong>📍 Location</strong>

                        <span>
                            ${escapeHtml(job.location)}
                        </span>

                    </div>


                    <div class="job-info-box">

                        <strong>💼 Experience</strong>

                        <span>
                            ${escapeHtml(job.experience)}
                        </span>

                    </div>


                    <div class="job-info-box">

                        <strong>💰 Salary</strong>

                        <span>
                            ₹${formatSalary(job.salary)}
                        </span>

                    </div>

                </div>


                <div class="job-description-section">

                    <h4>
                        📄 Job Description
                    </h4>

                    <p>
                        ${escapeHtml(job.description)}
                    </p>

                </div>


                <button
                    class="apply-button"
                    onclick="applyForJob(${Number(job.jobId)})">

                    🚀 Apply Now

                </button>

            </div>

        `;

    } catch (error) {

        console.error(error);

        alert("Unable to load job details.");

    }
}


// ================= APPLY FOR JOB =================

async function applyForJob(jobId) {

    const user = getLoggedInUser();

    if (!user || !user.token) {
        alert("Please login first.");
        window.location.href = "login.html";
        return;
    }

    if (user.role !== "jobseeker") {
        alert("Only job seekers can apply for jobs.");
        return;
    }

    try {

        // The applicant is identified by the session token, not by a client-sent user id
        const response = await apiFetch("/applications", {
            method: "POST",

            body: JSON.stringify({
                jobId: jobId
            })
        });

        if (response.ok) {

            alert("Application submitted successfully! 🎉");

        } else if (!handleSessionExpired(response)) {

            alert(await readError(response, "Unable to apply for this job."));

        }

    } catch (error) {

        console.error(error);

        alert("Cannot connect to the server.");
    }
}


// ================= MY APPLICATIONS =================

const applicationsContainer =
    document.getElementById("applicationsContainer");

if (applicationsContainer) {

    async function loadApplications() {

        const user = getLoggedInUser();

        if (!user || !user.token) {

            window.location.replace("login.html");

            return;
        }

        try {

            const response = await apiFetch(
                "/applications/user/" + encodeURIComponent(user.userId)
            );

            if (!response.ok) {

                if (!handleSessionExpired(response)) {
                    applicationsContainer.innerHTML =
                        "<p>Unable to load applications.</p>";
                }

                return;
            }

            const applications = await response.json();

            applicationsContainer.innerHTML = "";

            if (applications.length === 0) {

                applicationsContainer.innerHTML =
                    "<p>You have not applied for any jobs yet.</p>";

                return;
            }

            for (const application of applications) {

                const applicationCard =
                    document.createElement("div");

                applicationCard.className =
                    "application-card";

                applicationCard.innerHTML = `
                    <h2>${escapeHtml(application.jobTitle)}</h2>

                    <p>
                        🏢 ${escapeHtml(application.company)}
                    </p>

                    <p>
                        📍 ${escapeHtml(application.location)}
                    </p>

                    <p>
                        💰 Salary: ₹${formatSalary(application.salary)}
                    </p>

                    <p>
                        📅 Experience: ${escapeHtml(application.experience)}
                    </p>

                    <p class="application-status">
                        Status: ${escapeHtml(application.status)}
                    </p>
                `;

                applicationsContainer.appendChild(
                    applicationCard
                );
            }

        } catch (error) {

            console.error(error);

            applicationsContainer.innerHTML =
                "<p>Unable to load applications.</p>";
        }
    }

    loadApplications();
}


// ================= POST JOB =================

const postJobForm =
    document.getElementById("postJobForm");

if (postJobForm) {

    postJobForm.addEventListener("submit", async function(event) {

        event.preventDefault();

        const title =
            document.getElementById("jobTitle").value.trim();

        const company =
            document.getElementById("company").value.trim();

        const location =
            document.getElementById("jobLocation").value.trim();

        const salary =
            document.getElementById("salary").value;

        const experience =
            document.getElementById("experience").value.trim();

        const description =
            document.getElementById("description").value.trim();

        if (Number(salary) <= 0) {
            alert("Salary must be greater than zero.");
            return;
        }


        try {

            const response = await apiFetch("/jobs", {
                method: "POST",

                body: JSON.stringify({
                    title: title,
                    company: company,
                    location: location,
                    description: description,
                    salary: Number(salary),
                    experience: experience
                })
            });


            if (response.ok) {

                alert("Job posted successfully! 🎉");

                postJobForm.reset();

            } else if (!handleSessionExpired(response)) {

                alert(await readError(response, "Unable to post the job."));

            }

        } catch (error) {

            console.error(error);

            alert("Cannot connect to the server.");
        }

    });
}


// ================= RECRUITER APPLICANTS =================

const applicantsContainer =
    document.getElementById("applicantsContainer");

if (applicantsContainer) {

    async function loadApplicants() {

        try {

            // All applications for the jobs posted by the logged-in recruiter
            const response = await apiFetch("/applications/recruiter");

            const applicantCount =
                document.getElementById("applicantCount");

            if (!response.ok) {

                if (!handleSessionExpired(response)) {
                    applicantsContainer.innerHTML =
                        "<p>Unable to load applicants.</p>";
                }

                return;
            }

            const applications = await response.json();

            applicantsContainer.innerHTML = "";

            for (const application of applications) {

                const applicantCard =
                    document.createElement("div");

                applicantCard.className =
                    "application-card";

                const id = Number(application.applicationId);

                applicantCard.innerHTML = `
    <h2>${escapeHtml(application.applicantName)}</h2>

    <p>📧 Email: ${escapeHtml(application.applicantEmail)}</p>
    <p>💼 Applied for: ${escapeHtml(application.jobTitle)}</p>
    <p>🏢 Company: ${escapeHtml(application.company)}</p>
    <p>📍 Location: ${escapeHtml(application.location)}</p>

    <p class="application-status">
        Status: <span class="current-status">${escapeHtml(application.status)}</span>
    </p>

    <div class="application-management">

        <label for="status-${id}">
            Update Application Status
        </label>

        <select id="status-${id}"
                class="status-select">

            <option value="Applied"
                ${application.status === "Applied" ? "selected" : ""}>
                Applied
            </option>

            <option value="Shortlisted"
                ${application.status === "Shortlisted" ? "selected" : ""}>
                Shortlisted
            </option>

            <option value="Rejected"
                ${application.status === "Rejected" ? "selected" : ""}>
                Rejected
            </option>

        </select>

        <button
            class="update-status-button"
            onclick="updateApplicationStatus(${id}, this)">
            Update Status
        </button>

    </div>
`;

                applicantsContainer.appendChild(
                    applicantCard
                );
            }

            if (applicantCount) {
                applicantCount.textContent = String(applications.length);
            }

            if (applications.length === 0) {

                applicantsContainer.innerHTML =
                    "<p>No applicants yet.</p>";
            }

        } catch (error) {

            console.error(error);

            applicantsContainer.innerHTML =
                "<p>Unable to load applicants.</p>";
        }
    }

    loadApplicants();
}


// ================= PROFILE (fresh data from the server) =================

const profileNameElement = document.getElementById("profileName");

if (profileNameElement) {

    (async function refreshProfile() {

        if (!getLoggedInUser()) {
            return;
        }

        try {

            const response = await apiFetch("/users/me");

            if (response.status === 401) {
                handleSessionExpired(response);
                return;
            }

            if (!response.ok) {
                return;
            }

            const profile = await response.json();

            const roleText =
                profile.role === "jobseeker" ? "Job Seeker"
                    : profile.role === "recruiter" ? "Recruiter"
                    : profile.role;

            profileNameElement.textContent = profile.name;
            document.getElementById("profileCardName").textContent = profile.name;
            document.getElementById("profileEmail").textContent = profile.email;
            document.getElementById("profileRole").textContent = roleText;
            document.getElementById("profileCardRole").textContent = roleText;

        } catch (error) {
            // Keep the data from localStorage that the page already shows
            console.error(error);
        }
    })();
}


// ================= LOGOUT =================

function logout() {

    const user = getLoggedInUser();

    // Tell the server to forget the token (best effort), then clear the browser
    if (user && user.token) {

        fetch(API_BASE + "/users/logout", {
            method: "POST",
            headers: { "Authorization": "Bearer " + user.token },
            keepalive: true   // lets the request finish even though the page navigates away
        }).catch(function() {});
    }

    clearSession();

    window.location.href = "login.html";
}


// ================= UPDATE APPLICATION STATUS =================

async function updateApplicationStatus(applicationId, button) {

    const card = button.closest(".application-card");

    const statusSelect = card.querySelector(".status-select");

    const currentStatus = card.querySelector(".current-status");

    const newStatus = statusSelect.value;

    button.disabled = true;
    button.textContent = "Updating...";

    try {

        const response = await apiFetch(
            "/applications/"
            + applicationId
            + "/status?status="
            + encodeURIComponent(newStatus),
            {
                method: "PUT"
            }
        );

        if (!response.ok) {

            if (!handleSessionExpired(response)) {
                alert(await readError(response, "Unable to update application status."));
            }

            return;
        }

        const updatedApplication = await response.json();

        currentStatus.textContent = updatedApplication.status;

        const statusBadge = card.querySelector(".application-status");

        statusBadge.classList.remove(
            "status-applied",
            "status-shortlisted",
            "status-rejected"
        );

        statusBadge.classList.add(
            "status-" + updatedApplication.status.toLowerCase()
        );

        alert(
            "Application status updated to "
            + updatedApplication.status
            + " successfully!"
        );

    } catch (error) {

        console.error(error);

        alert("Unable to update application status.");

    } finally {

        button.disabled = false;
        button.textContent = "Update Status";

    }
}
