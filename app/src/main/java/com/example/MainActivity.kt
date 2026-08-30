package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.tooling.preview.Preview
import com.example.ui.KidsCameraScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

class MainActivity : ComponentActivity() {

  companion object {
    private const val TAG = "MainActivityAdMob"
    private const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-9532592617674983/7107736301"
  }

  private var adView: AdView? = null
  private var interstitialAd: InterstitialAd? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    // Initialize the Google Mobile Ads SDK
    MobileAds.initialize(this) { initializationStatus ->
      Log.d(TAG, "AdMob MobileAds initialized: $initializationStatus")
    }

    // Set XML content layout with sticky banner AdView
    setContentView(R.layout.activity_main)

    // Load and show sticky Banner Ad
    adView = findViewById(R.id.adView)
    val bannerAdRequest = AdRequest.Builder().build()
    adView?.loadAd(bannerAdRequest)

    // Preload Interstitial Ad in background
    loadInterstitialAd()

    // Attach Jetpack Compose View
    val composeView = findViewById<ComposeView>(R.id.composeView)
    composeView.setContent {
      MyApplicationTheme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background
        ) {
          KidsCameraScreen(
            onPhotoSaved = {
              showInterstitialAd()
            }
          )
        }
      }
    }
  }

  private fun loadInterstitialAd() {
    val adRequest = AdRequest.Builder().build()
    InterstitialAd.load(
      this,
      INTERSTITIAL_AD_UNIT_ID,
      adRequest,
      object : InterstitialAdLoadCallback() {
        override fun onAdLoaded(ad: InterstitialAd) {
          Log.d(TAG, "Interstitial Ad Loaded successfully")
          interstitialAd = ad
          setupInterstitialCallbacks(ad)
        }

        override fun onAdFailedToLoad(loadAdError: LoadAdError) {
          Log.w(TAG, "Interstitial Ad Failed to load: ${loadAdError.message}")
          interstitialAd = null
        }
      }
    )
  }

  private fun setupInterstitialCallbacks(ad: InterstitialAd) {
    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
      override fun onAdDismissedFullScreenContent() {
        Log.d(TAG, "Interstitial Ad Dismissed")
        interstitialAd = null
        // Pre-load the next interstitial for future photo saves
        loadInterstitialAd()
      }

      override fun onAdFailedToShowFullScreenContent(adError: AdError) {
        Log.w(TAG, "Interstitial Ad Failed to show: ${adError.message}")
        interstitialAd = null
        loadInterstitialAd()
      }

      override fun onAdShowedFullScreenContent() {
        Log.d(TAG, "Interstitial Ad Showed full screen")
      }
    }
  }

  private fun showInterstitialAd() {
    runOnUiThread {
      val ad = interstitialAd
      if (ad != null) {
        ad.show(this)
      } else {
        Log.d(TAG, "Interstitial Ad wasn't ready yet; loading one for next time.")
        loadInterstitialAd()
      }
    }
  }

  override fun onPause() {
    adView?.pause()
    super.onPause()
  }

  override fun onResume() {
    super.onResume()
    adView?.resume()
  }

  override fun onDestroy() {
    adView?.destroy()
    super.onDestroy()
  }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
  Text(text = "Hello $name!", modifier = modifier)
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
  MyApplicationTheme { Greeting("Android") }
}


