# AdMob follow-ups

- Mediation (Meta, AppLovin, Unity): not added. Needs adapter dependencies, manifest/app-ads.txt/consent
  changes and AdMob console setup; also confirm adapter support for the Next-Gen SDK. Initialize stays
  once via `AdMobManager.initializeSdkIfEligible`.
- Create an interstitial ad unit and set `am_interstitial_ad_unit` (currently `XX`, so release builds skip the Measure ad).
