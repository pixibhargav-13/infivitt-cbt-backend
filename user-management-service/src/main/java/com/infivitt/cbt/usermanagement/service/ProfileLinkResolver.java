package com.infivitt.cbt.usermanagement.service;

/**
 * Finds the academic profile (teacher / student row) behind an account. Implemented by the academic
 * module, which depends on this one - the interface lives here so sign-in can embed the ids in the
 * token without this module knowing about teachers or students.
 */
public interface ProfileLinkResolver {

  Long teacherIdForUser(Long userId);

  Long studentIdForUser(Long userId);
}
