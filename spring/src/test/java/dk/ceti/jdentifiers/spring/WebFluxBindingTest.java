package dk.ceti.jdentifiers.spring;

import dk.ceti.jdentifiers.id.GID;
import dk.ceti.jdentifiers.id.ID;
import dk.ceti.jdentifiers.id.IDAble;
import dk.ceti.jdentifiers.id.LID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

class WebFluxBindingTest {

    interface User extends IDAble {
    }

    interface Trace extends IDAble {
    }

    interface Device extends IDAble {
    }

    @RestController
    static class UserController {

        @GetMapping("/users/{id}")
        String user(@PathVariable ID<User> id) {
            return "user " + id.asLong();
        }

        @GetMapping("/devices/{id}")
        String device(@PathVariable LID<Device> id) {
            return "device " + id.asInt();
        }

        @GetMapping("/traces")
        String trace(@RequestParam GID<Trace> id) {
            return "trace " + id.asUUID();
        }

        @GetMapping("/owners")
        String owners(@RequestParam List<ID<User>> ids) {
            return ids.toString();
        }

        @GetMapping("/search")
        String search(@RequestParam(required = false) ID<User> owner) {
            return owner == null ? "any" : "owner " + owner.asLong();
        }
    }

    private final WebTestClient client = WebTestClient
        .bindToController(new UserController())
        .formatters(JdentifiersConverters::register)
        .build();

    @Test
    void binds_id_path_variable() {
        client.get().uri("/users/00000000000000ff").exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("user 255");
    }

    @Test
    void binds_lid_path_variable() {
        client.get().uri("/devices/0000002a").exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("device 42");
    }

    @Test
    void binds_gid_request_param() {
        client.get().uri("/traces?id=018f3c4e-8a2b-7c3d-9e4f-5a6b7c8d9e0f").exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("trace 018f3c4e-8a2b-7c3d-9e4f-5a6b7c8d9e0f");
    }

    @Test
    void invalid_id_is_bad_request() {
        client.get().uri("/users/not-an-id").exchange()
            .expectStatus().isBadRequest();
    }

    @Test
    void empty_optional_param_binds_null() {
        client.get().uri("/search?owner=").exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("any");
    }

    @Test
    void binds_comma_separated_list() {
        client.get().uri("/owners?ids=00000000000000ff, 0000000000000001").exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("[00000000000000ff, 0000000000000001]");
    }

    @Test
    void blank_list_element_binds_null_element() {
        client.get().uri("/owners?ids=00000000000000ff,,0000000000000001").exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("[00000000000000ff, null, 0000000000000001]");
    }

    @Test
    void blank_required_param_is_bad_request() {
        client.get().uri("/traces?id=").exchange()
            .expectStatus().isBadRequest();
    }
}
