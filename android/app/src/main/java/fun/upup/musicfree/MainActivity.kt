package `fun`.upup.musicfree

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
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

  /** 当前被高亮的 View，只清自己设过的那个，避免误清 RN 自己的 foreground */
  private var tvFocusedView: View? = null

  /**
   * TV 焦点高亮：手机版 React Native 只把焦点移到 View 上，不画任何视觉反馈，
   * 遥控器操作等于盲操。这里挂一次全局焦点监听，给获得焦点的 View 设一圈描边
   * （foreground），一处生效、覆盖全部界面。
   *
   * 用 foreground 而不是 background：background 会和 RN 自己设的背景色/圆角冲突，
   * 而 foreground 绘制在内容之上、参与 View 自身的坐标变换，滚动和布局变化都不用
   * 自己算坐标，离开焦点时置空即可复原。
   *
   * （View 只有公开的 setDefaultFocusHighlightEnabled，能设自定义 drawable 的
   *  setDefaultFocusHighlight 是 @hide，编译不过，所以走 foreground。）
   */
  private fun installTvFocusHighlight() {
    val decor = window?.decorView ?: return
    val dm = resources.displayMetrics
    val strokeWidth = (3f * dm.density).toInt().coerceAtLeast(2)
    val cornerRadius = 10f * dm.density
    // 全屏容器（页面根 View）也常拿到焦点，给它画框等于整屏一圈，跳过
    val maxW = dm.widthPixels * 0.92f
    val maxH = dm.heightPixels * 0.70f

    decor.viewTreeObserver.addOnGlobalFocusChangeListener { _, newFocus ->
      if (tvFocusedView !== newFocus) {
        tvFocusedView?.let { stale ->
          stale.foreground = null
          stale.invalidate()
        }
        tvFocusedView = null
      }

      val target = newFocus ?: return@addOnGlobalFocusChangeListener
      if (target === tvFocusedView) return@addOnGlobalFocusChangeListener
      if (target.width > maxW && target.height > maxH) return@addOnGlobalFocusChangeListener

      // 每个 View 各自持有 drawable：共用实例时 setBounds 会互相覆盖，框会跑到别处
      val ring = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(Color.TRANSPARENT)
        setStroke(strokeWidth, 0xFF6FE3FF.toInt())
        this.cornerRadius = cornerRadius
      }
      target.foreground = ring
      tvFocusedView = target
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
