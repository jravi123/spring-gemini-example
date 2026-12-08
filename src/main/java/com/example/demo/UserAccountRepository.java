package com.example.demo;

import com.google.cloud.spring.data.datastore.repository.DatastoreRepository;

/**
 * Spring Data Cloud Datastore repository for {@link UserAccount} entities.
 */
public interface UserAccountRepository extends DatastoreRepository<UserAccount, String> {
}
