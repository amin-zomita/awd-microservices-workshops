package com.awd.candidature;

import com.awd.candidature.config.FeignAuthInterceptor;
import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;

/** Test unitaire de la propagation du jeton (Workshop 6), sans Spring ni Keycloak. */
class FeignAuthInterceptorTest {

    private final FeignAuthInterceptor interceptor = new FeignAuthInterceptor();

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void copiesAuthorizationHeaderOfIncomingRequest() {
        MockHttpServletRequest incoming = new MockHttpServletRequest();
        incoming.addHeader("Authorization", "Bearer jeton-factice");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(incoming));

        RequestTemplate outgoing = new RequestTemplate();
        interceptor.apply(outgoing);

        assertThat(outgoing.headers().get("Authorization")).containsExactly("Bearer jeton-factice");
    }

    @Test
    void doesNothingWhenIncomingRequestHasNoToken() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));

        RequestTemplate outgoing = new RequestTemplate();
        interceptor.apply(outgoing);

        assertThat(outgoing.headers()).doesNotContainKey("Authorization");
    }

    @Test
    void doesNothingOutsideAnHttpRequest() {
        // Ex. thread d'arrière-plan : aucune requête courante dans RequestContextHolder
        RequestTemplate outgoing = new RequestTemplate();
        interceptor.apply(outgoing);

        assertThat(outgoing.headers()).isEmpty();
    }
}
