package com.payroll.attendance;

import com.payroll.attendance.dto.ApiResponse;
import com.payroll.attendance.exception.AttendanceExceptionHandler;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class AttendanceExceptionHandlerTest {

    private final AttendanceExceptionHandler exceptionHandler = new AttendanceExceptionHandler();

    @Test
    void validationErrorsKeepTheLegacyStatusEnvelopeAndFieldMap() throws Exception {
        Method fixture = getClass().getDeclaredMethod("validationFixture", String.class);
        BeanPropertyBindingResult bindingResult =
                new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "name", "must not be blank"));
        MethodArgumentNotValidException exception =
                new MethodArgumentNotValidException(new MethodParameter(fixture, 0), bindingResult);

        var response = exceptionHandler.handleValidation(exception);
        ApiResponse<?> body = response.getBody();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(body).isNotNull();
        assertThat(body.success()).isFalse();
        assertThat(body.message()).isEqualTo("Validation failed");
        assertThat(body.errors()).isEqualTo(Map.of("name", "must not be blank"));
    }

    @Test
    void integrityErrorsKeepLegacyServerStatusWithoutLeakingDatabaseDetails() {
        var response = exceptionHandler.handleUnexpected(
                new DataIntegrityViolationException("sensitive database diagnostic"));
        ApiResponse<?> body = response.getBody();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(body).isNotNull();
        assertThat(body.success()).isFalse();
        assertThat(body.message()).isEqualTo("An unexpected error occurred");
        assertThat(body.errors()).isNull();
        assertThat(body.message()).doesNotContain("sensitive database diagnostic");
    }

    @Test
    void constraintViolationsUseTheLegacyBadRequestEnvelopeWithoutAnErrorsMap() {
        var response = exceptionHandler.handleConstraintViolation(
                new ConstraintViolationException("legacy constraint violation", Set.of()));
        ApiResponse<?> body = response.getBody();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(body).isNotNull();
        assertThat(body.success()).isFalse();
        assertThat(body.message()).isEqualTo("legacy constraint violation");
        assertThat(body.errors()).isNull();
    }

    @Test
    void handlerMethodValidationUsesTheLegacyGenericServerErrorEnvelope() {
        var response = exceptionHandler.handleMethodValidation(
                mock(HandlerMethodValidationException.class));
        ApiResponse<?> body = response.getBody();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(body).isNotNull();
        assertThat(body.success()).isFalse();
        assertThat(body.message()).isEqualTo("An unexpected error occurred");
        assertThat(body.errors()).isNull();
    }

    @SuppressWarnings("unused")
    private void validationFixture(String value) {
    }
}
