package com.tattle.alert;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AlertRepository extends MongoRepository<Alert, String> {

    List<Alert> findTop20ByOrderByCreatedAtDesc();
}
