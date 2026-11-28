package com.hepburn.autodaka.ui.theme

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 沉浸式页面骨架：标题固定在顶部浮层，内容从标题下方开始、滚动时可以钻到标题底下，
 * 标题下面垫一层渐变蒙层保证文字可读（和底部悬浮胶囊是同一套做法）。
 *
 * [content] 的参数是标题栏的实际高度，列表把它当作顶部内边距即可。
 */
@Composable
fun ImmersivePage(
  header: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  enableBounce: Boolean = true,
  /** 内容滚到标题下面的蒙层浓度，null 时按是否设了壁纸自动取。 */
  headerScrimAlpha: Float? = null,
  /**
   * 列表离顶部的进度（0..1），决定标题蒙层的浓度。
   * 用真实滚动距离而不是「有没有离开顶部」的布尔值：后者会让内容区稍微一动，
   * 蒙层就直接跳到实色（整条标题发白）。恢复滚动位置后不会再收到滚动回调，也靠它兜底。
   */
  scrollProgress: () -> Float = { 0f },
  content: @Composable (topInset: Dp) -> Unit,
) {
  val dark = LocalGlassStyle.current.dark
  val scrimBase = MaterialTheme.colorScheme.surface
  val hasWallpaper = LocalGlassBackdrop.current != null
  val bounce = rememberBounceState()
  val maxBouncePx = with(LocalDensity.current) { 72.dp.toPx() }
  val gapPx = with(LocalDensity.current) { 6.dp.toPx() }

  // 标题高度必须在排版阶段就量出来，再据此给内容定顶部内边距：
  // 以前靠 onSizeChanged 回写状态，新页面第一帧按 0 高度排版，会看到内容"先顶上去再落下来"。
  SubcomposeLayout(modifier.fillMaxSize()) { constraints ->
    val headerPlaceables = subcompose(HeaderSlot) {
      Box(
        Modifier
          .fillMaxWidth()
          .drawBehind {
            val hold = 10.dp.toPx()
            val fade = 26.dp.toPx()
            // 列表在顶部时几乎不要蒙层（标题直接压在背景上）；
            // 一旦内容滚到标题底下，蒙层淡入成实色条把底下的文字盖掉，避免和标题打架。
            // 实色区再往下多盖 10dp，内容不会正好贴着标题下沿露出来。
            // 上滑回弹会把内容整块往上推（短页面列表本身滚不动），
            // 上移量和正常滚动一样按 ScrimSolidPx 线性计入蒙层：
            // 拉一点点只会淡淡地压一层，不会「稍微一动整条标题就变白」；
            // 拉到 140px 时同样是实色，和长列表滚到标题底下时完全一致。
            val lift = if (enableBounce && bounce.offset < 0f) -bounce.offset else 0f
            val scrolled = if (!enableBounce) 1f
            else maxOf(
              scrollProgress(),
              bounce.scrolled / ScrimSolidPx,
              lift / ScrimSolidPx,
            ).coerceIn(0f, 1f)
            val rest = if (dark) 0.18f else 0.10f
            val peak = headerScrimAlpha ?: if (hasWallpaper) 0.88f else 0.97f
            val alpha = rest + scrolled * (peak - rest)
            val total = size.height + hold + fade
            drawRect(
              brush = Brush.verticalGradient(
                0f to scrimBase.copy(alpha = alpha),
                ((size.height + hold) / total) to scrimBase.copy(alpha = alpha * 0.97f),
                1f to Color.Transparent,
              ),
              size = Size(size.width, total),
            )
          },
      ) {
        header()
      }
    }.map { it.measure(constraints.copy(minHeight = 0)) }

    val headerHeight = headerPlaceables.maxOfOrNull { it.height } ?: 0
    val topInset = (headerHeight + gapPx).toDp()

    val contentPlaceables = subcompose(ContentSlot) {
      Box(
        Modifier
          .fillMaxSize()
          .then(if (enableBounce) Modifier.bounceScroll(bounce, maxBouncePx) else Modifier),
      ) {
        content(topInset)
      }
    }.map { it.measure(constraints) }

    layout(constraints.maxWidth, constraints.maxHeight) {
      contentPlaceables.forEach { it.place(0, 0) }
      headerPlaceables.forEach { it.place(0, 0) }
    }
  }
}

private object HeaderSlot
private object ContentSlot

/** 列表滚过这个距离（或上滑回弹走完这个距离）后，标题蒙层已是实色（px，约 51dp）。 */
private const val ScrimSolidPx = 140f

/** 按已经滚过的像素算蒙层进度；滚动容器只给得出 px 时用它。 */
fun headerProgressForPx(px: Int): Float = (px / ScrimSolidPx).coerceIn(0f, 1f)

/**
 * LazyColumn 的滚动进度：第一项还没滚完时按像素折算（0..1），
 * 一旦有整项滚出屏幕就直接算完全离开顶部。
 */
fun headerProgressForList(state: LazyListState): Float =
  if (state.firstVisibleItemIndex > 0) 1f
  else headerProgressForPx(state.firstVisibleItemScrollOffset)

/** 列表回弹状态：边缘拉动时的位移（px），松手后弹回 0。 */
@Stable
class BounceState(private val scope: CoroutineScope) {
  var offset by mutableFloatStateOf(0f)

  /** 列表离顶部的累计距离（px），标题蒙层用它决定要不要淡入。 */
  var scrolled by mutableFloatStateOf(0f)

  private var settleJob: Job? = null

  /** 新的手势开始时取消还没弹完的回位，保证随时可以再拉一次。 */
  fun stopSettle() {
    settleJob?.cancel()
    settleJob = null
  }

  /** 松手后弹回 0：在自己的协程里跑，不占住 fling，连续拉动不会被卡住。 */
  fun settle() {
    stopSettle()
    if (offset == 0f) return
    settleJob = scope.launch {
      animate(
        initialValue = offset,
        targetValue = 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 430f),
      ) { value, _ -> offset = value }
      offset = 0f
    }
  }
}

@Composable
fun rememberBounceState(): BounceState {
  val scope = rememberCoroutineScope()
  return remember { BounceState(scope) }
}

/**
 * 边缘回弹：在系统默认拉伸之外，再给内容一段带阻尼的位移，松手用弹簧弹回，
 * 比原生 Android 的拉伸更「弹」一点。
 */
fun Modifier.bounceScroll(state: BounceState, maxPx: Float): Modifier = this
  .nestedScroll(
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
        state.stopSettle()
        val before = state.offset
        if (before == 0f) return Offset.Zero
        // 往回拉的时候先把位移收回来，手感才跟手
        val used = when {
          before > 0f && available.y < 0f -> maxOf(before + available.y, 0f) - before
          before < 0f && available.y > 0f -> minOf(before + available.y, 0f) - before
          else -> 0f
        }
        if (used == 0f) return Offset.Zero
        state.offset = before + used
        return Offset(0f, used)
      }

      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        // 累计列表的滚动距离，标题蒙层据此淡入。
        // 手指上滑（看下面的内容）时 consumed.y 为负，所以取反才是"已滚下去的距离"。
        if (consumed.y != 0f) {
          state.scrolled = (state.scrolled - consumed.y).coerceAtLeast(0f)
        }
        if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
        // 越界的那部分：留一点阻尼后吃掉，系统默认拉伸就不会再叠加。
        // 上下两个方向都一样处理；上滑时内容钻到标题下面，蒙层会跟着上移量提前变实
        // （见 ImmersivePage 的绘制），标题不会被内容压住。
        val next = (state.offset + available.y * 0.38f).coerceIn(-maxPx, maxPx)
        state.offset = next
        return Offset(0f, available.y)
      }

      override suspend fun onPreFling(available: Velocity): Velocity = Velocity.Zero

      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        // 不在这里等待动画，交给独立协程弹回，下一次拉动立刻能响应
        state.settle()
        return available
      }
    }
  )
  .offset { IntOffset(0, state.offset.roundToInt()) }
