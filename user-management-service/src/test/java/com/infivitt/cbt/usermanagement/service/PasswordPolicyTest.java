package com.infivitt.cbt.usermanagement.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.infivitt.cbt.common.exception.BusinessRuleException;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

  private final PasswordPolicy policy = new PasswordPolicy();

  @Test
  void rejectsWeakPasswords() {
    assertThatThrownBy(() -> policy.validate("short1")).isInstanceOf(BusinessRuleException.class);
    assertThatThrownBy(() -> policy.validate("lettersonly")).isInstanceOf(BusinessRuleException.class);
    assertThatThrownBy(() -> policy.validate("12345678")).isInstanceOf(BusinessRuleException.class);
    assertThatCode(() -> policy.validate("Exam2026!")).doesNotThrowAnyException();
  }

  @RepeatedTest(20)
  void generatedPasswordsPassThePolicy() {
    assertThatCode(() -> policy.validate(policy.generate())).doesNotThrowAnyException();
  }
}
