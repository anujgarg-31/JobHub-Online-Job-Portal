package com.jobhub.jobportal.integration;

import com.jobhub.jobportal.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full-stack test: real controllers, services, JPA and an in-memory H2 database
 * (MySQL mode, see src/test/resources/application.properties). No MySQL is needed.
 */
@SpringBootTest
class JobPortalApiIntegrationTest {

    @Autowired
    WebApplicationContext context;
    @Autowired
    UserRepository userRepository;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    // ---------- helpers ----------

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private ResultActions register(String name, String email, String password, String role) throws Exception {
        String json = "{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"" + password
                + "\",\"role\":\"" + role + "\"}";
        return mvc.perform(post("/api/users/register").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String loginBody(String email, String password, String role) throws Exception {
        String json = "{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"role\":\"" + role + "\"}";
        return mvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\":\"?([^\",}]+)\"?").matcher(json);
        assertTrue(m.find(), "field " + name + " not found in " + json);
        return m.group(1);
    }

    /** Registers + logs in and returns {token, userId}. */
    private String[] createUser(String role) throws Exception {
        String email = unique(role) + "@example.com";
        register("Test " + role, email, "secret1", role).andExpect(status().isCreated());
        String body = loginBody(email, "secret1", role);
        return new String[]{field(body, "token"), field(body, "userId")};
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private String jobJson(String title, double salary) {
        return "{\"title\":\"" + title + "\",\"company\":\"ABC Tech\",\"location\":\"Noida\","
                + "\"description\":\"Build things\",\"salary\":" + salary + ",\"experience\":\"0-2 years\"}";
    }

    private String postJob(String token, String title, double salary) throws Exception {
        String body = mvc.perform(post("/api/jobs").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(jobJson(title, salary)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return field(body, "jobId");
    }

    // ---------- tests ----------

    @Test
    void register_neverReturnsPassword_andStoresBcryptHash() throws Exception {
        String email = unique("hash") + "@example.com";

        register("Hash Tester", email, "secret1", "jobseeker")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("jobseeker"))
                .andExpect(content().string(not(containsString("password"))))
                .andExpect(content().string(not(containsString("secret1"))));

        String stored = userRepository.findByEmailIgnoreCase(email).orElseThrow().getPassword();
        assertTrue(stored.startsWith("$2"), "password must be stored as a BCrypt hash");
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        String email = unique("dup") + "@example.com";
        register("First", email, "secret1", "jobseeker").andExpect(status().isCreated());

        register("Second", email.toUpperCase(), "secret1", "recruiter")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("An account with this email already exists."));
    }

    @Test
    void register_invalidInput_returns400WithFieldErrors() throws Exception {
        register("", "not-an-email", "123", "admin")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.role").exists());
    }

    @Test
    void login_wrongPassword_returns401_andResponseHasNoPassword() throws Exception {
        String email = unique("login") + "@example.com";
        register("Login Tester", email, "secret1", "jobseeker").andExpect(status().isCreated());

        mvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"wrong-pass\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password."));

        String ok = loginBody(email, "secret1", "jobseeker");
        assertTrue(ok.contains("\"token\""));
        assertTrue(!ok.contains("password"));
    }

    @Test
    void login_withWrongRole_returns403() throws Exception {
        String email = unique("role") + "@example.com";
        register("Role Tester", email, "secret1", "jobseeker").andExpect(status().isCreated());

        mvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"secret1\",\"role\":\"recruiter\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void protectedEndpoints_withoutToken_return401() throws Exception {
        mvc.perform(get("/api/applications/user/1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/jobs").contentType(MediaType.APPLICATION_JSON).content(jobJson("X", 1000)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownJob_returns404_andBadId_returns400() throws Exception {
        mvc.perform(get("/api/jobs/999999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Job not found."));
        mvc.perform(get("/api/jobs/abc")).andExpect(status().isBadRequest());
    }

    @Test
    void profile_me_returnsLoggedInUser() throws Exception {
        String[] seeker = createUser("jobseeker");

        mvc.perform(get("/api/users/me").header("Authorization", bearer(seeker[0])))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(Integer.parseInt(seeker[1])))
                .andExpect(content().string(not(containsString("password"))));

        mvc.perform(get("/api/users/" + (Integer.parseInt(seeker[1]) + 100000))
                        .header("Authorization", bearer(seeker[0])))
                .andExpect(status().isNotFound());
    }

    @Test
    void jobs_postSearchSortAndRoleChecks() throws Exception {
        String[] recruiter = createUser("recruiter");
        String[] seeker = createUser("jobseeker");
        String tag = unique("tag");

        // role checks on posting
        mvc.perform(post("/api/jobs").header("Authorization", bearer(seeker[0]))
                        .contentType(MediaType.APPLICATION_JSON).content(jobJson(tag + " Dev", 1000)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/jobs").header("Authorization", bearer(recruiter[0]))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"company\":\"A\",\"location\":\"B\",\"description\":\"C\","
                                + "\"salary\":-5,\"experience\":\"1\"}"))
                .andExpect(status().isBadRequest());

        String lowId = postJob(recruiter[0], tag + " Junior", 300000);
        postJob(recruiter[0], tag + " Senior", 900000);

        // get by id
        mvc.perform(get("/api/jobs/" + lowId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(tag + " Junior"))
                .andExpect(jsonPath("$.recruiterId").value(Integer.parseInt(recruiter[1])));

        // public list contains it
        mvc.perform(get("/api/jobs")).andExpect(status().isOk())
                .andExpect(content().string(containsString(tag + " Junior")));

        // search (case-insensitive) with and without location
        mvc.perform(get("/api/jobs/search").param("keyword", tag.toUpperCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/jobs/search").param("keyword", tag).param("location", "nowhere"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // sort by salary: highest first by default, lowest first with order=asc
        mvc.perform(get("/api/jobs/sort-by-salary").param("keyword", tag))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].salary").value(900000.0))
                .andExpect(jsonPath("$[1].salary").value(300000.0));
        mvc.perform(get("/api/jobs/sort-by-salary").param("keyword", tag).param("order", "asc"))
                .andExpect(jsonPath("$[0].salary").value(300000.0));
    }

    @Test
    void applicationWorkflow_applyListAndUpdateStatus() throws Exception {
        String[] recruiter = createUser("recruiter");
        String[] otherRecruiter = createUser("recruiter");
        String[] seeker = createUser("jobseeker");
        String[] otherSeeker = createUser("jobseeker");
        String jobId = postJob(recruiter[0], unique("Flow"), 500000);
        String applyJson = "{\"jobId\":" + jobId + ",\"userId\":" + otherSeeker[1] + "}"; // userId must be ignored

        // apply: ok once, duplicate -> 409, recruiter -> 403, anonymous -> 401, unknown job -> 404
        String created = mvc.perform(post("/api/applications").header("Authorization", bearer(seeker[0]))
                        .contentType(MediaType.APPLICATION_JSON).content(applyJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("Applied"))
                .andExpect(jsonPath("$.userId").value(Integer.parseInt(seeker[1])))
                .andExpect(jsonPath("$.jobId").value(Integer.parseInt(jobId)))
                .andReturn().getResponse().getContentAsString();
        String applicationId = field(created, "applicationId");

        mvc.perform(post("/api/applications").header("Authorization", bearer(seeker[0]))
                        .contentType(MediaType.APPLICATION_JSON).content(applyJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You have already applied for this job."));
        mvc.perform(post("/api/applications").header("Authorization", bearer(recruiter[0]))
                        .contentType(MediaType.APPLICATION_JSON).content(applyJson))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(applyJson))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/applications").header("Authorization", bearer(seeker[0]))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"jobId\":999999}"))
                .andExpect(status().isNotFound());

        // my applications: own list ok, someone else's -> 403
        mvc.perform(get("/api/applications/user/" + seeker[1]).header("Authorization", bearer(seeker[0])))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].jobTitle").exists())
                .andExpect(jsonPath("$[0].status").value("Applied"));
        mvc.perform(get("/api/applications/user/" + seeker[1]).header("Authorization", bearer(otherSeeker[0])))
                .andExpect(status().isForbidden());

        // applicants: owner ok, other recruiter / seeker -> 403
        mvc.perform(get("/api/applications/job/" + jobId).header("Authorization", bearer(recruiter[0])))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].applicantEmail").exists())
                .andExpect(content().string(not(containsString("password"))));
        mvc.perform(get("/api/applications/job/" + jobId).header("Authorization", bearer(otherRecruiter[0])))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/applications/job/" + jobId).header("Authorization", bearer(seeker[0])))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/applications/recruiter").header("Authorization", bearer(recruiter[0])))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/applications/recruiter").header("Authorization", bearer(otherRecruiter[0])))
                .andExpect(jsonPath("$.length()").value(0));

        // recruiter may read the applicant's profile; another seeker may not
        mvc.perform(get("/api/users/" + seeker[1]).header("Authorization", bearer(recruiter[0])))
                .andExpect(status().isOk());
        mvc.perform(get("/api/users/" + seeker[1]).header("Authorization", bearer(otherSeeker[0])))
                .andExpect(status().isForbidden());

        // status updates
        String url = "/api/applications/" + applicationId + "/status";
        mvc.perform(put(url).param("status", "Shortlisted").header("Authorization", bearer(recruiter[0])))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Shortlisted"));
        mvc.perform(put(url).param("status", "Rejected").header("Authorization", bearer(recruiter[0])))
                .andExpect(jsonPath("$.status").value("Rejected"));
        mvc.perform(put(url).param("status", "Hired").header("Authorization", bearer(recruiter[0])))
                .andExpect(status().isBadRequest());
        mvc.perform(put(url).param("status", "Rejected").header("Authorization", bearer(otherRecruiter[0])))
                .andExpect(status().isForbidden());
        mvc.perform(put(url).param("status", "Rejected").header("Authorization", bearer(seeker[0])))
                .andExpect(status().isForbidden());
        mvc.perform(put(url).param("status", "Rejected"))
                .andExpect(status().isUnauthorized());
    }
}
