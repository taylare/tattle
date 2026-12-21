package com.tattle.simulation;

import com.tattle.transaction.Place;
import java.util.List;

/** The made-up world the simulator draws from. Every shop and cardholder is fictional. */
final class World {

    static final List<Place> CITIES = List.of(
            new Place("Sydney", "Australia", -33.87, 151.21),
            new Place("Melbourne", "Australia", -37.81, 144.96),
            new Place("Perth", "Australia", -31.95, 115.86),
            new Place("Auckland", "New Zealand", -36.85, 174.76),
            new Place("Singapore", "Singapore", 1.35, 103.82),
            new Place("Tokyo", "Japan", 35.68, 139.69),
            new Place("Mumbai", "India", 19.08, 72.88),
            new Place("Cape Town", "South Africa", -33.92, 18.42),
            new Place("Rome", "Italy", 41.90, 12.50),
            new Place("London", "United Kingdom", 51.51, -0.13),
            new Place("New York", "United States", 40.71, -74.01),
            new Place("Los Angeles", "United States", 34.05, -118.24),
            new Place("Mexico City", "Mexico", 19.43, -99.13),
            new Place("Sao Paulo", "Brazil", -23.55, -46.63));

    static final List<String> CARDHOLDERS = List.of(
            "Ada", "Bruno", "Chloe", "Dev", "Elena", "Felix", "Grace", "Hugo", "Imani", "Jonah",
            "Keiko", "Liam", "Mina", "Noah", "Olive", "Pablo", "Quinn", "Rosa", "Sam", "Tara",
            "Uma", "Viktor", "Wren", "Xander", "Yuki", "Zara", "Arlo", "Bea", "Caleb", "Daisy",
            "Emil", "Freya", "Gus", "Hana", "Ivan", "June", "Kofi", "Lola", "Marco", "Nadia");

    static final List<String> SHOPS = List.of(
            "Plum & Pantry", "Corner Crumb Bakery", "Little Fern Florist", "Moonbean Coffee",
            "The Paper Fox", "Night Owl Books", "Saltbush Grocer", "Button & Thread", "Peach Street Deli");

    static final List<String> ONLINE_SHOPS = List.of(
            "Sock Drawer", "Teapot Club", "Pixel Pets", "Plant Mail");

    static final List<String> LUXURY_SHOPS = List.of(
            "Gilded Watch Co", "Velvet Row Jewellers", "Aurora Electronics");

    private World() {
    }
}
