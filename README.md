# Tattle

Fraud alerts that explain themselves. Built with Java 21, Spring Boot and MongoDB.

Tattle scores simulated card payments as they happen. When one looks wrong, it says why in plain
English and shows its evidence. Visitors can cause some trouble of their own and watch it get caught.

> Tattle is a portfolio project. Every person, shop and payment in it is made up.

## How it works

1. The simulator, or a visitor, sends a payment.
2. The scoring service loads the card's profile and recent payments, then runs every rule.
3. The payment is saved. A score of 60 or more also saves an alert with its reasons and evidence.
4. MongoDB change streams notice what was saved, and Server-Sent Events carry it to the dashboard.

| Rule | Fires when | Points |
| --- | --- | --- |
| Impossible travel | Two in-person uses are further apart than a passenger jet could manage | 70 |
| Spending spike | The amount is over 5 times the card's usual and well outside its normal range | 40 |
| Rapid repeats | 5 or more purchases within 2 minutes | 35 |

## Decisions worth a look

- **Purchases on one card take turns.** Otherwise two arriving together would each miss the other.
  `TattleFlowTest` sends five at once to prove it.
- **Fraud never becomes normal.** Only spotless purchases update a card's usual spending, and an
  alert never updates its last known location.
- **"Usual" is never recalculated.** Welford's method keeps a running average and spread, so scoring
  costs the same however long a card's history gets.
- **Alerts carry their own evidence.** The dashboard needs one read, and an alert still makes sense
  after its payments have expired.
- **Old data removes itself.** Expiry indexes keep payments for a day and alerts for a week.
- **Nobody watching, nothing running.** The simulator only works while a dashboard is open and visible.

The per-card locks live in memory, so this design is for one running copy. Several copies would need
the cards split between them, for example with a partitioned queue.

## Run it

You need Java 21 and Maven, but not MongoDB. This uses an in-memory stand-in.

```bash
mvn spring-boot:test-run
```

Then open http://localhost:8082.

To use a real database, set `MONGODB_URI` and run `mvn spring-boot:run`. Change streams need a
replica set, which every Atlas cluster already is.

```bash
mvn test
```

CI repeats the tests against real MongoDB.

## API

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/live` | Server-Sent Events named `transaction` and `alert` |
| GET | `/api/alerts` | Latest 20 alerts, with reasons and evidence |
| GET | `/api/transactions` | Latest 25 scored payments |
| GET | `/api/stats` | Totals for the last 24 hours |
| POST | `/api/scenarios/{name}` | `TWO_PLACES`, `CARD_TESTING` or `BIG_PURCHASE` |
| GET | `/api/health` | Checks the app and its database |

## Tuning the rules

Points and thresholds live under `tattle` in `src/main/resources/application.yml`. To add a rule,
write a class that implements `FraudRule`. Spring finds it, and nothing else in scoring changes.

## Deploying

See [deploy/README.md](deploy/README.md).

## Credits

Map dots from [Natural Earth](https://www.naturalearthdata.com) (public domain). Typeface is
Bricolage Grotesque, under the SIL Open Font License.
