package com.shervin_hms_project.hms.ward;

import com.jayway.jsonpath.JsonPath;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WardIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;

    @Test
    void anAdminSetsUpAWardAndStaffKeepItsBedsUpToDate() throws Exception {
        User admin = createUser("ADMIN");
        User admissionStaff = createUser("ADMISSION");
        User nurse = createUser("NURSE");
        User frontDesk = createUser("FRONT_DESK");
        String name = "Test ward " + UUID.randomUUID();
        String wardBody = "{\"name\":\"%s\",\"floor\":\"3F\"}".formatted(name);

        call(admissionStaff, HttpMethod.POST, "/api/wards", wardBody, 403);
        int ward = read(call(admin, HttpMethod.POST, "/api/wards", wardBody, 201), "$.ward.id");
        call(admin, HttpMethod.POST, "/api/wards", wardBody.toLowerCase().replace("\"3f\"", "\"4F\""), 409);
        call(admin, HttpMethod.POST, "/api/wards", "{\"name\":\" \"}", 400);

        String roomBody = "{\"wardId\":%d,\"number\":\"201\",\"type\":\"Private\"}".formatted(ward);
        int room = read(call(admin, HttpMethod.POST, "/api/rooms", roomBody, 201), "$.rooms[0].id");
        call(admin, HttpMethod.POST, "/api/rooms", roomBody, 409);
        String bedBody = "{\"roomId\":%d,\"number\":\"201-A\"}".formatted(room);
        int bed = read(call(admin, HttpMethod.POST, "/api/beds", bedBody, 201), "$.rooms[0].beds[0].id");
        call(admin, HttpMethod.POST, "/api/beds", bedBody, 409);
        call(admin, HttpMethod.PUT, "/api/beds/" + bed, bedBody.replace("201-A", "201-B"), 200);

        String status = "/api/beds/" + bed + "/status";
        call(nurse, HttpMethod.PATCH, status, "{\"status\":\"CLEANING\"}", 403);
        call(admissionStaff, HttpMethod.PATCH, status, "{\"status\":\"OCCUPIED\"}", 400);
        call(admissionStaff, HttpMethod.PATCH, status, "{\"status\":\"MAINTENANCE\"}", 200);
        call(admissionStaff, HttpMethod.GET, "/api/wards/abc/beds", null, 400);
        call(admissionStaff, HttpMethod.PATCH, "/api/beds/999999999/status", "{\"status\":\"CLEANING\"}", 404);

        call(frontDesk, HttpMethod.GET, "/api/wards", null, 403);
        List<Integer> maintenance = read(call(nurse, HttpMethod.GET, "/api/wards", null, 200),
                "$[?(@.id == %d)].maintenance".formatted(ward));
        assertEquals(List.of(1), maintenance);
        String beds = call(nurse, HttpMethod.GET, "/api/wards/" + ward + "/beds", null, 200);
        assertEquals("201-B", read(beds, "$.rooms[0].beds[0].number"));
        assertEquals("MAINTENANCE", read(beds, "$.rooms[0].beds[0].status"));
    }

    private User createUser(String roleName) {
        return userRepository.save(User.builder()
                .email(UUID.randomUUID() + "@test.local").passwordHash("not-used")
                .role(roleRepository.findByName(roleName).orElseThrow()).build());
    }

    private String call(User actor, HttpMethod method, String url, String body, int expectedStatus) throws Exception {
        var builder = request(method, url).with(user(UserPrincipal.fromUser(actor))).with(csrf());
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mockMvc.perform(builder).andReturn().getResponse();
        assertEquals(expectedStatus, response.getStatus(), method + " " + url + ": " + response.getContentAsString());
        return response.getContentAsString();
    }

    private <T> T read(String json, String path) {
        return JsonPath.read(json, path);
    }
}
