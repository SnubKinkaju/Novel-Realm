package com.novelrealm.module.release;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.novelrealm.platform.security.JwtService;
import com.novelrealm.platform.security.SecurityConfig;
import com.novelrealm.platform.security.TokenService;

@WebMvcTest(ReleaseController.class)
@Import({SecurityConfig.class, ReleaseConfig.class})
@TestPropertySource(properties = "app.release.version=1.3.0")
class ReleaseControllerTest {

    private static final String RELEASES = "https://github.com/SnubKinkaju/Novel-Realm/releases";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private TokenService tokenService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private AuthenticationSuccessHandler googleSignIn;

    @Test
    void anAnonymousCallLearnsTheReleaseAndWhereItsApkIs() {
        assertThat(mvc.get().uri("/api/releases/latest"))
                .hasStatus(HttpStatus.OK)
                .bodyJson()
                .isLenientlyEqualTo("""
                        {
                          "version": "1.3.0",
                          "apkUrl": "%s/download/v1.3.0/novel-realm-1.3.0.apk",
                          "notesUrl": "%s/tag/v1.3.0",
                          "minimumVersion": null
                        }
                        """.formatted(RELEASES, RELEASES));
    }

    @Test
    void aServerWithoutAReleaseAdvertisesNone() {
        LatestReleaseResponse latest = new ReleaseController(new ReleaseProperties("", "", "SnubKinkaju/Novel-Realm"))
                .latest()
                .getBody();

        assertThat(latest).isEqualTo(new LatestReleaseResponse(null, null, null, null));
    }

    @Test
    void aMinimumVersionIsAdvertisedOnlyWhenSet() {
        LatestReleaseResponse latest = new ReleaseController(
                new ReleaseProperties(" 1.4.0 ", "1.3.0", "SnubKinkaju/Novel-Realm"))
                .latest()
                .getBody();

        assertThat(latest).isNotNull();
        assertThat(Objects.requireNonNull(latest).version()).isEqualTo("1.4.0");
        assertThat(latest.minimumVersion()).isEqualTo("1.3.0");
    }
}
