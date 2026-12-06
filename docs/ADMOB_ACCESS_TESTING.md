# AdMob access-unlock test configuration

This branch is a development build. It deliberately uses Google's official test ad identifiers.

## Test ad identifiers currently compiled into the app

- Test application ID: `ca-app-pub-3940256099942544~3347511713`
- Test home banner unit: `ca-app-pub-3940256099942544/6300978111`
- Test rewarded unit: `ca-app-pub-3940256099942544/5224354917`

Do not click or test with production ad units during development. The test identifiers must remain in place until the integration has been validated.

## Production identifiers reserved for a later release

- Production application ID: `ca-app-pub-9112760487355171~4868525040`
- Production home banner unit: `ca-app-pub-9112760487355171/9867879903` (`SMH_Home_Banner`)
- Production rewarded unit: `ca-app-pub-9112760487355171/1821868927` (`SMH_Rewarded_Unlock`)

These production values are documented only; they are not compiled into this test build. Switch to them only for a deliberate production release after the app/ad setup and policy requirements have been checked.

## Access rules implemented

- The free trial starts at the student's first authenticated or demo use.
- The first seven minutes elapse continuously, including while the app is closed or offline.
- At seven minutes elapsed, a three-minute grace period begins. Its countdown runs only while the app is in the foreground and is saved when the app goes to the background.
- A successfully earned rewarded-ad callback grants two hours of access to the whole app. The two-hour period elapses continuously, including while the app is closed or offline.
- When the two-hour unlock expires, another three-minute foreground-only grace period is provided.
- The home banner is displayed only on the Home screen.
- The app uses local SharedPreferences timestamps. This is suitable for the requested initial implementation but is not tamper-proof: clearing app data or changing the device clock can affect local access state. A server-validated entitlement would be required for stronger enforcement.

## Release checklist

1. Complete testing with Google's test ad identifiers.
2. Confirm banner placement, rewarded-ad loading, ad dismissal without reward, and successful reward callback behaviour.
3. Review AdMob app readiness and policy status before enabling production ads.
4. Check consent requirements for users in regions where Google requires consent messaging (including the EEA, UK and Switzerland).
5. Replace test identifiers with the documented production identifiers only in the production release configuration.
