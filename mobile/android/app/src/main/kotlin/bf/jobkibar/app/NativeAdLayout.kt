package bf.jobkibar.app

import android.content.Context
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import io.flutter.FlutterInjector
import io.flutter.plugins.googlemobileads.NativeAdFactory

/**
 * Annonce AdMob aux couleurs des campagnes de JobKibar : fond doré et étiquette « Pub ». Seuls les éléments fournis par
 * l'annonceur se touchent, jamais le fond.
 */
class NativeAdLayout(private val context: Context) : NativeAdFactory {
    override fun createNativeAd(ad: NativeAd, customOptions: Map<String, Any>?): NativeAdView {
        val view = LayoutInflater.from(context).inflate(R.layout.native_ad, null) as NativeAdView
        view.findViewById<TextView>(R.id.ad_badge).apply {
            text = customOptions?.get("badge") as? String ?: "Pub"
            contentDescription = customOptions?.get("label") as? String ?: "Publicité"
            typeface = font("Poppins-SemiBold")
        }
        view.advertiserView =
            view.show(R.id.ad_advertiser, ad.advertiser?.ifBlank { null } ?: ad.store, "Montserrat-Bold")
        view.headlineView = view.show(R.id.ad_headline, ad.headline, "Montserrat-Bold")
        view.bodyView = view.show(R.id.ad_body, ad.body, "Roboto-Regular")
        view.callToActionView = view.show(R.id.ad_action, ad.callToAction, "Poppins-SemiBold")
        view.iconView =
            view.findViewById<ImageView>(R.id.ad_icon).apply {
                val icon = ad.icon?.drawable
                setImageDrawable(icon)
                visibility = if (icon == null) View.GONE else View.VISIBLE
            }
        view.mediaView = view.findViewById(R.id.ad_media)
        view.setNativeAd(ad)
        return view
    }

    /** Un élément que l'annonceur n'a pas fourni ne laisse pas de vide. */
    private fun View.show(id: Int, value: String?, font: String): TextView =
        findViewById<TextView>(id).apply {
            text = value
            typeface = font(font)
            visibility = if (value.isNullOrBlank()) View.GONE else View.VISIBLE
        }

    /** Police fournie avec l'application Flutter. */
    private fun font(name: String): Typeface =
        Typeface.createFromAsset(
            context.assets,
            FlutterInjector.instance().flutterLoader().getLookupKeyForAsset("assets/fonts/$name.ttf"),
        )
}
