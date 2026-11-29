package ext

import com.android.build.api.dsl.CommonExtension

fun CommonExtension.androidSdkConfiguration() {
  compileSdk {
    version = release(37) {
      minorApiLevel = 1
    }
  }
  defaultConfig.minSdk = 30
}
