package com.example.security

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.example.R

data class DialerIconOption(
  val key: String,
  val aliasClassName: String,
  val label: String,
  val subtitle: String,
  val backgroundDrawableRes: Int,
  val foregroundDrawableRes: Int?,
  val rasterPreviewRes: Int? = null,
)

object DialerIconManager {
  const val DEFAULT_KEY = "classic"

  val options: List<DialerIconOption> =
    listOf(
      DialerIconOption(
        key = "classic",
        aliasClassName = "com.example.LauncherClassic",
        label = "Emerald Classic",
        subtitle = "Clean green phone icon",
        backgroundDrawableRes = R.drawable.ic_launcher_background,
        foregroundDrawableRes = null,
        rasterPreviewRes = R.drawable.dialer_icon_green_1798190106437,
      ),
      DialerIconOption(
        key = "sage_ribbon",
        aliasClassName = "com.example.LauncherSageRibbon",
        label = "Sage Gloss",
        subtitle = "Soft green with glossy ribbon",
        backgroundDrawableRes = R.drawable.ic_dialer_sage_ribbon_bg,
        foregroundDrawableRes = R.drawable.ic_dialer_sage_ribbon_fg,
      ),
      DialerIconOption(
        key = "bright_phone",
        aliasClassName = "com.example.LauncherBrightPhone",
        label = "Bright Phone",
        subtitle = "Vibrant classic phone green",
        backgroundDrawableRes = R.drawable.ic_dialer_bright_phone_bg,
        foregroundDrawableRes = R.drawable.ic_dialer_bright_phone_fg,
      ),
      DialerIconOption(
        key = "pixel_blue",
        aliasClassName = "com.example.LauncherPixelBlue",
        label = "Royal Blue",
        subtitle = "Stock blue phone disguise",
        backgroundDrawableRes = R.drawable.ic_dialer_pixel_blue_bg,
        foregroundDrawableRes = R.drawable.ic_dialer_pixel_blue_fg,
      ),
      DialerIconOption(
        key = "sky_minimal",
        aliasClassName = "com.example.LauncherSkyMinimal",
        label = "Light Sky",
        subtitle = "Daylight white and sky blue",
        backgroundDrawableRes = R.drawable.ic_dialer_sky_minimal_bg,
        foregroundDrawableRes = R.drawable.ic_dialer_sky_minimal_fg,
      ),
      DialerIconOption(
        key = "slate_keypad",
        aliasClassName = "com.example.LauncherSlateKeypad",
        label = "Slate Keypad",
        subtitle = "Dark stealth dot keypad",
        backgroundDrawableRes = R.drawable.ic_dialer_slate_keypad_bg,
        foregroundDrawableRes = R.drawable.ic_dialer_slate_keypad_fg,
      ),
      DialerIconOption(
        key = "ocean_teal",
        aliasClassName = "com.example.LauncherOceanTeal",
        label = "Ocean Teal",
        subtitle = "Teal handset with call waves",
        backgroundDrawableRes = R.drawable.ic_dialer_ocean_teal_bg,
        foregroundDrawableRes = R.drawable.ic_dialer_ocean_teal_fg,
      ),
      DialerIconOption(
        key = "coral_rose",
        aliasClassName = "com.example.LauncherCoralRose",
        label = "Coral Rose",
        subtitle = "Warm rose with soft halo",
        backgroundDrawableRes = R.drawable.ic_dialer_coral_rose_bg,
        foregroundDrawableRes = R.drawable.ic_dialer_coral_rose_fg,
      ),
      DialerIconOption(
        key = "amber_gold",
        aliasClassName = "com.example.LauncherAmberGold",
        label = "Amber Gold",
        subtitle = "Warm sunset orange phone",
        backgroundDrawableRes = R.drawable.ic_dialer_amber_gold_bg,
        foregroundDrawableRes = R.drawable.ic_dialer_amber_gold_fg,
      ),
      DialerIconOption(
        key = "indigo_pro",
        aliasClassName = "com.example.LauncherIndigoPro",
        label = "Indigo Keypad",
        subtitle = "Violet modern dot keypad",
        backgroundDrawableRes = R.drawable.ic_dialer_indigo_pro_bg,
        foregroundDrawableRes = R.drawable.ic_dialer_indigo_pro_fg,
      ),
    )

  fun findByKey(key: String?): DialerIconOption =
    options.firstOrNull { it.key == key } ?: options.first()

  fun getActiveIcon(context: Context): DialerIconOption {
    val pm = context.packageManager
    val pkg = context.packageName
    for (option in options) {
      val state = pm.getComponentEnabledSetting(ComponentName(pkg, option.aliasClassName))
      if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
        return option
      }
    }
    return findByKey(VaultPreferences(context).selectedDialerIconKey)
  }

  /**
   * Switches the real Android home-screen launcher icon using activity aliases.
   * Enables the target alias before disabling others so there is never a moment
   * with zero active launcher entry points.
   */
  fun applyIcon(context: Context, option: DialerIconOption) {
    val pm = context.packageManager
    val pkg = context.packageName

    pm.setComponentEnabledSetting(
      ComponentName(pkg, option.aliasClassName),
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      PackageManager.DONT_KILL_APP,
    )

    for (other in options) {
      if (other.key == option.key) continue
      val component = ComponentName(pkg, other.aliasClassName)
      if (pm.getComponentEnabledSetting(component) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
        pm.setComponentEnabledSetting(
          component,
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
          PackageManager.DONT_KILL_APP,
        )
      }
    }

    VaultPreferences(context).selectedDialerIconKey = option.key
  }
}
