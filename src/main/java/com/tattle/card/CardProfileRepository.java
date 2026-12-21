package com.tattle.card;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface CardProfileRepository extends MongoRepository<CardProfile, String> {
}
