package lk.nelum.banking.platform.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@ExtendWith(OutputCaptureExtension.class)
class RequestLogFilterTest {

    @Test
    void logsResultCallerAndErrorLocation(CapturedOutput output) throws Exception {
        new RequestLogFilter().doFilter(new MockHttpServletRequest("POST", "/api/v1/payments"),
                new MockHttpServletResponse(), (request, response) -> {
                    request.setAttribute(RequestLogFilter.CALLER, "user 42");
                    request.setAttribute(RequestLogFilter.HANDLER, "PaymentController.authorise");
                    request.setAttribute(RequestLogFilter.ERROR_CODE, "INVALID_OTP");
                    request.setAttribute(RequestLogFilter.ERROR_AT, "AuthService.verify:10");
                    ((MockHttpServletResponse) response).setStatus(422);
                });
        assertThat(output).contains("WARN", "POST /api/v1/payments -> 422", "called by user 42",
                "handled by PaymentController.authorise",
                "INVALID_OTP at AuthService.verify:10");
    }

    @Test
    void neverLogsAccountNumbersQueriesOrLineBreaks(CapturedOutput output) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/v1/accounts/100010001001\nfake");
        request.setQueryString("nic=199000000001");
        new RequestLogFilter().doFilter(request, new MockHttpServletResponse(), (req, res) -> { });
        assertThat(output).doesNotContain("199000000001").contains("fake").doesNotContain("\nfake");
        assertThat(LogText.path("/internal/v1/accounts/100010001001")).isEqualTo("/internal/v1/accounts/***");
    }

    @Test
    void errorLocationPointsAtOurCode() {
        assertThat(LogText.location(ApiException.notFound("Account")))
                .startsWith("RequestLogFilterTest.errorLocationPointsAtOurCode:");
    }
}
