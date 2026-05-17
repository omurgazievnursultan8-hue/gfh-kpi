package com.gfh.kpi.auth.password;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.gfh.kpi.common.exception.ApiException;
import com.gfh.kpi.common.exception.ErrorCode;
import com.gfh.kpi.settings.SystemSettingService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class PasswordPolicyValidatorTest {

    @Mock
    SystemSettingService settings;

    PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    PasswordPolicyValidator validator;

    @BeforeEach
    void setUp() {
        when(settings.getInt("password_min_length", 10)).thenReturn(10);
        when(settings.getInt("password_history_size", 5)).thenReturn(5);
        validator = new PasswordPolicyValidator(new PasswordDictionary(), encoder, settings);
    }

    @Test
    void acceptsCompliantPassword() {
        assertThatCode(() -> validator.validate("Str0ng#Pass!", List.of()))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsTooShort() {
        assertViolation("Ab1#xyz", "MIN_LENGTH");
    }

    @Test
    void rejectsMissingUppercase() {
        assertViolation("str0ng#pass!", "REQUIRE_UPPERCASE");
    }

    @Test
    void rejectsMissingDigit() {
        assertViolation("Strong#Pass!", "REQUIRE_DIGIT");
    }

    @Test
    void rejectsMissingSpecial() {
        assertViolation("Str0ngPass12", "REQUIRE_SPECIAL");
    }

    @Test
    void rejectsCommonPassword() {
        // "password" is in the blacklist; still long/complex enough otherwise to isolate the rule
        assertViolation("password", "COMMON_PASSWORD");
    }

    @Test
    void rejectsReusedPassword() {
        String reused = "Old#Pass123";
        String hash = encoder.encode(reused);
        assertThatThrownBy(() -> validator.validate(reused, List.of(hash)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(violations((ApiException) ex)).contains("PASSWORD_REUSED"));
    }

    @SuppressWarnings("unchecked")
    private static List<String> violations(ApiException ex) {
        return (List<String>) ex.details().get("violations");
    }

    private void assertViolation(String password, String expected) {
        assertThatThrownBy(() -> validator.validate(password, List.of()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.errorCode()).isEqualTo(ErrorCode.WEAK_PASSWORD);
                    assertThat(violations(api)).contains(expected);
                });
    }
}
