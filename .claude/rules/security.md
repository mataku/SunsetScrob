# Security

Never write API keys, access tokens, secrets, passwords or private keys into a source file: this repository is public, and anything committed stays in its history.
Last.fm credentials go from `local.properties` through `generateLastFmApiCredentials` into the generated `LastFmApiCredentials` object in `:data:api`. Do not read them through `BuildConfig`.
