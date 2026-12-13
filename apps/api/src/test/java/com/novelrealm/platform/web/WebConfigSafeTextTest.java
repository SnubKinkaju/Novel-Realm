package com.novelrealm.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The text of every request, through a controller of the test that echoes what it reads. */
@WebMvcTest(controllers = WebConfigSafeTextTest.EchoController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "com\\.novelrealm\\.(module\\.account|platform\\.security)\\..*"))
@Import(WebConfigSafeTextTest.EchoController.class)
@WithMockUser
class WebConfigSafeTextTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void aNulInABodyIsRefusedWithItsField() {
        assertThat(post("""
                {"body": "a\\u0000b", "tags": []}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("""
                        {"status": 400, "code": "VALIDATION_FAILED", "args": {},
                         "violations": [{"field": "body", "code": "UNSAFE_CHARACTER", "args": {}}]}
                        """);
    }

    @Test
    void aNulInAListOfABodyIsRefusedWithItsIndex() {
        assertThat(post("""
                {"body": "fine", "tags": ["fine", "a\\u0000"]}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("""
                        {"violations": [{"field": "tags[1]", "code": "UNSAFE_CHARACTER", "args": {}}]}
                        """);
    }

    @Test
    void halfOfASurrogatePairIsRefused() {
        assertThat(post("""
                {"body": "a\\ud83db", "tags": []}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("""
                        {"violations": [{"field": "body", "code": "UNSAFE_CHARACTER", "args": {}}]}
                        """);
    }

    @Test
    void anEmojiAndTheOtherControlCharactersPass() {
        assertThat(post("""
                {"body": "\\ud83d\\udd25 a\\u0001b\\tc", "tags": ["\\u00e9"]}
                """))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isStrictlyEqualTo("""
                        {"body": "\\ud83d\\udd25 a\\u0001b\\tc", "tags": ["é"]}
                        """);
    }

    @Test
    void aBodyThatIsNotJsonKeepsItsAnswer() {
        assertThat(post("{")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aNulInAQueryParameterIsRefused() {
        assertThat(mvc.get().uri("/probe/search").param("q", "a\0b"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("""
                        {"status": 400, "code": "UNSAFE_CHARACTER", "args": {}}
                        """);
    }

    @Test
    void aQueryParameterWithoutNulIsRead() {
        assertThat(mvc.get().uri("/probe/search").param("q", "ombre"))
                .hasStatus(HttpStatus.OK)
                .hasBodyTextEqualTo("ombre");
    }

    private MockMvcTester.MockMvcRequestBuilder post(String json) {
        return mvc.post().uri("/probe/echo").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json);
    }

    record EchoRequest(String body, List<String> tags) {
    }

    @RestController
    static class EchoController {

        @PostMapping("/probe/echo")
        EchoRequest echo(@RequestBody EchoRequest request) {
            return request;
        }

        @GetMapping("/probe/search")
        String search(@RequestParam String q) {
            return q;
        }
    }
}
