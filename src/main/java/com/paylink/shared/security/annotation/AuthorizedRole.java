package com.paylink.shared.security.annotation;

import com.paylink.shared.security.enums.Role;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a controller or handler method that is limited to the given roles. */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface AuthorizedRole {
  /**
   * Returns the roles that are allowed to call the annotated handler.
   *
   * @return the allowed roles
   */
  Role[] value();
}
