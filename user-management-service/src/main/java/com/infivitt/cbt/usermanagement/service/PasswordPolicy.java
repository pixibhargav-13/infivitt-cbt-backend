package com.infivitt.cbt.usermanagement.service;

import com.infivitt.cbt.common.exception.BusinessRuleException;
import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/** Password strength rule and generator for temporary passwords. */
@Component
public class PasswordPolicy {

  // No 0/O/1/l/I: temporary passwords get read aloud and copied off printed slips.
  private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
  private static final String LOWER = "abcdefghijkmnpqrstuvwxyz";
  private static final String DIGITS = "23456789";
  private static final String SYMBOLS = "@#$%&*";

  private final SecureRandom random = new SecureRandom();

  public void validate(String password) {
    if (password == null || password.length() < 8) {
      throw new BusinessRuleException("Password must be at least 8 characters long.");
    }
    if (password.length() > 128) {
      throw new BusinessRuleException("Password must be at most 128 characters long.");
    }
    boolean letter = password.chars().anyMatch(Character::isLetter);
    boolean digit = password.chars().anyMatch(Character::isDigit);
    if (!letter || !digit) {
      throw new BusinessRuleException("Password must contain at least one letter and one digit.");
    }
  }

  /** 10 characters with at least one of each class. */
  public String generate() {
    String all = UPPER + LOWER + DIGITS + SYMBOLS;
    char[] out = new char[10];
    out[0] = pick(UPPER);
    out[1] = pick(LOWER);
    out[2] = pick(DIGITS);
    out[3] = pick(SYMBOLS);
    for (int i = 4; i < out.length; i++) out[i] = pick(all);
    for (int i = out.length - 1; i > 0; i--) {
      int j = random.nextInt(i + 1);
      char t = out[i];
      out[i] = out[j];
      out[j] = t;
    }
    return new String(out);
  }

  private char pick(String chars) {
    return chars.charAt(random.nextInt(chars.length()));
  }
}
