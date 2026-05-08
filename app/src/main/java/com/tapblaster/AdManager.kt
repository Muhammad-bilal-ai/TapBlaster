package com.tapblaster

import android.app.Activity
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * AdManager — wraps AdMob interstitial + banner loading.
 *
 * Replace TEST_INTERSTITIAL_ID and TEST_BANNER_ID with your real
 * AdMob ad unit IDs before publishing.
 */
object AdManager {

    private const val TAG = "AdManager"

    private const val INTERSTITIAL_ID = BuildConfig.ADMOB_INTERSTITIAL_ID
    private const val BANNER_ID       = BuildConfig.ADMOB_BANNER_ID

    private var interstitialAd: InterstitialAd? = null
    private var adsGamesShown = 0

    fun init(activity: Activity) {
        MobileAds.initialize(activity) {
            Log.d(TAG, "AdMob initialised")
            loadInterstitial(activity)
        }
    }

    private fun loadInterstitial(activity: Activity) {
        val req = AdRequest.Builder().build()
        InterstitialAd.load(
            activity,
            INTERSTITIAL_ID,
            req,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    Log.d(TAG, "Interstitial loaded")
                }
                override fun onAdFailedToLoad(err: LoadAdError) {
                    interstitialAd = null
                    Log.w(TAG, "Interstitial failed: ${err.message}")
                }
            },
        )
    }

    /**
     * Call after every game over. Shows an ad every 3 game-overs to avoid
     * frustrating players.
     */
    fun maybeShowInterstitial(activity: Activity, onDismissed: () -> Unit) {
        adsGamesShown++
        if ((adsGamesShown % 3 != 0) || (interstitialAd == null)) {
            onDismissed()
            return
        }
        interstitialAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                loadInterstitial(activity)   // pre-load next one
                onDismissed()
            }
            override fun onAdFailedToShowFullScreenContent(err: AdError) {
                onDismissed()
            }
        }
        interstitialAd?.show(activity)
    }

    /** Create and return a ready-to-add BannerView (add it to your layout). */
    fun createBanner(activity: Activity): AdView {
        val adView = AdView(activity)
        adView.adUnitId = BANNER_ID
        adView.setAdSize(AdSize.BANNER)
        adView.loadAd(AdRequest.Builder().build())
        return adView
    }
}
