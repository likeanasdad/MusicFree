package `fun`.upup.musicfree

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.View
import com.facebook.react.ReactActivity
import com.facebook.react.ReactActivityDelegate
import com.facebook.react.defaults.DefaultNewArchitectureEntryPoint.fabricEnabled
import com.facebook.react.defaults.DefaultReactActivityDelegate
import com.swmansion.rnscreens.fragment.restoration.RNScreensFragmentFactory
import expo.modules.splashscreen.SplashScreenManager
import `fun`.upup.musicfree.appWidget.WidgetIntents

class MainActivity : ReactActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    supportFragmentManager.fragmentFactory = RNScreensFragmentFactory()
    SplashScreenManager.registerOnActivity(this)
    super.onCreate(savedInstanceState)
    // 重建（savedInstanceState 非空）时系统重发的是旧 Intent，不算新的入口
    if (savedInstanceState == null) WidgetIntents.markNowPlayingRequested(intent)
    installTvFocusHighlight()
  }

  /**
   * TV 焦点高亮：手机版 React Native 只把焦点移到 View 上，不画任何视觉反馈，
   * 遥控器操作等于盲操。这里挂一次全局焦点监听，给获得焦点的 View 装上系统级的
   * 默认高亮（defaultFocusHighlight），一处生效、覆盖全部界面，且高亮由系统跟随
   * View 的位置与滚动绘制，不需要自己算坐标。
   *
   * API 26 以下没有这两个接口，直接跳过（电视端最低 Android 11，走得到）。
   */
  private fun installTvFocusHighlight() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
      return
    }

    val decor = window?.decorView ?: return
    val density = resources.displayMetrics.density
    val strokeWidth = (3f * density).toInt().coerceAtLeast(2)
    val cornerRadius = 12f * density

    decor.viewTreeObserver.addOnGlobalFocusChangeListener { _, newFocus ->
      val target: View = newFocus ?: return@addOnGlobalFocusChangeListener
      // 每个 View 各自持有 drawable：同一个实例被多个 View 共用时，绘制过程中的
      // setBounds 会互相覆盖，高亮会跑到别的元素上
      val ring = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(Color.TRANSPARENT)
        setStroke(strokeWidth, 0xFF6FE3FF.toInt())
        this.cornerRadius = cornerRadius
      }
      target.defaultFocusHighlightEnabled = true
      target.defaultFocusHighlight = ring
      target.invalidate()
    }
  }

  /**
   * singleTask 下外部入口走这里。只有正在播放页入口才 setIntent 并记一笔（React 未就绪时系统那次 url 事件
   * 会被丢掉，由 JS 就绪后一次性消费，重复送达也只跳一次页）；打开文件等其它 Intent 保持原交付路径，
   * 否则启动阶段 getInitialURL 与 url 事件会各处理一次、同一个文件播两遍
   */
  override fun onNewIntent(intent: Intent) {
    if (WidgetIntents.isNowPlaying(intent)) {
      setIntent(intent)
      WidgetIntents.markNowPlayingRequested(intent)
    }
    super.onNewIntent(intent)
  }

  /**
   * Returns the name of the main component registered from JavaScript. This is used to schedule
   * rendering of the component.
   */
  override fun getMainComponentName(): String = "MusicFree"

  /**
   * Returns the instance of the [ReactActivityDelegate]. We use [DefaultReactActivityDelegate]
   * which allows you to enable New Architecture with a single boolean flags [fabricEnabled]
   */
  override fun createReactActivityDelegate(): ReactActivityDelegate =
      DefaultReactActivityDelegate(this, mainComponentName, fabricEnabled)
}
