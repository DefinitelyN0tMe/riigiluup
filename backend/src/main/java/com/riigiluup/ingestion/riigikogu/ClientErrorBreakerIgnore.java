package com.riigiluup.ingestion.riigikogu;

import org.springframework.web.client.HttpClientErrorException;

import java.util.function.Predicate;

/**
 * Circuit-breaker ignore predicate ({@code resilience4j.circuitbreaker.instances.riigikogu
 * .ignoreExceptionPredicate}). A 4xx answer means the source is up and rejected that particular
 * request (bad parameters, a new limit, a missing resource), not that it is down. Counting those
 * let one malformed request type open the breaker and stall every importer: on 11.12.2026 the
 * source started rejecting ranges over one year with 418, and profile views kept the breaker open
 * for two days. 429 (rate limited) still counts, since backing off is then the right reaction.
 */
public class ClientErrorBreakerIgnore implements Predicate<Throwable> {

    @Override
    public boolean test(Throwable t) {
        return t instanceof HttpClientErrorException e
                && e.getStatusCode().is4xxClientError()
                && e.getStatusCode().value() != 429;
    }
}
