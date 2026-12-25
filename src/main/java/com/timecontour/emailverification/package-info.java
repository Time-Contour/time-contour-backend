/** Owns the future verification-code lifecycle: expiration, attempts and confirmation. */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {"identity :: api", "notifications :: api", "shared"}
)
package com.timecontour.emailverification;
