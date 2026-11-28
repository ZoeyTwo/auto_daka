package com.hepburn.autodaka.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.IntOffset
import com.hepburn.autodaka.ui.theme.LocalBackdropPainter

/** 二级页面推入时的减速曲线：起步快、收尾慢，滑动到尾段自然停住，不会硬邦邦地刹住。 */
private val PageEasing = CubicBezierEasing(0.22f, 0.61f, 0f, 1f)

/**
 * 二级页面的转场宿主。
 *
 * 进入：新页面从右侧整页推入，旧页面向左让出 1/5 宽度（视差）；
 * 返回：反过来，旧页面向右滑走，上一页从左侧 1/5 处回到原位。
 *
 * [depth] 用来判断方向：返回时目标页层级更浅，就走反向动画。
 *
 * 页面本身是透明的（背景由根节点统一绘制），两页叠在一起时会文字压文字，
 * 所以这里每一页先自己铺一遍背景（[LocalBackdropPainter]），动画期间就是两张完整的页面在滑动。
 *
 * 一级页（[depth] 为 0）是"回来"的页面：用 [SaveableStateHolder] 把它的滚动位置、
 * 它自己内部的页面栈这些 rememberSaveable 状态存下来，从二级页返回时原样恢复；
 * 二级页每次进入都是新页面，状态不保留。
 */
@Composable
fun <T> AnimatedPageHost(
  targetState: T,
  depth: (T) -> Int,
  modifier: Modifier = Modifier,
  content: @Composable (T) -> Unit,
) {
  val paintBackdrop = LocalBackdropPainter.current
  val stateHolder = rememberSaveableStateHolder()
  AnimatedContent(
    targetState = targetState,
    modifier = modifier.fillMaxSize(),
    transitionSpec = {
      val forward = depth(targetState) > depth(initialState)
      val slide = tween<IntOffset>(durationMillis = 320, easing = PageEasing)
      if (forward) {
        // 新页面压在上面推入
        pageTransform(
          enter = slideInHorizontally(slide) { it },
          exit = slideOutHorizontally(slide) { -it / 5 },
          targetOnTop = true,
        )
      } else {
        // 返回时旧页面在上面滑走，露出下面的上一页
        pageTransform(
          enter = slideInHorizontally(slide) { -it / 5 },
          exit = slideOutHorizontally(slide) { it },
          targetOnTop = false,
        )
      }
    },
    label = "page",
  ) { page ->
    Box(
      Modifier
        .fillMaxSize()
        .drawBehind { paintBackdrop() },
    ) {
      if (depth(page) == 0) {
        stateHolder.SaveableStateProvider(page as Any) { content(page) }
      } else {
        content(page)
      }
    }
  }
}

private fun pageTransform(
  enter: EnterTransition,
  exit: ExitTransition,
  targetOnTop: Boolean,
): ContentTransform = (enter togetherWith exit).apply {
  targetContentZIndex = if (targetOnTop) 1f else -1f
}