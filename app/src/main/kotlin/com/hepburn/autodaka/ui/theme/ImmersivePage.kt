package com.hepburn.autodaka.ui.theme

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
 * 页面骨架：标题栏固定在顶部（实底色 + 下缘一条细线），内容从标题栏下方开始，从它底下滚过去时被盖住。
 *
 * [content] 的参数是标题栏的实际高度，列表把它当作顶部内边距即可。
 */
@Composable
fun ImmersivePage(
  header: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  enableBounce: Boolean = true,
  /** null 时标题栏是实底；地图页传 0–1，让地图从标题栏底下透出来。 */
  headerScrimAlpha: Float? = null,
  /**
   * 列表离顶部的进度（0..1）。保留参数是为了不改各个页面的调用；
   * 标题栏现在始终是实底，这个值不再影响标题栏的绘制。
   */
  scrollProgress: () -> Float = { 0f },
  content: @Composable (topInset: Dp) -> Unit,
) {
  val cs = MaterialTheme.colorScheme
  val style = LocalStyle.current
  val look = style.card
  // 「套框白纸」：整页是一圈浅色框，标题栏也是框色；内容是一张带大圆角的白纸，铺到屏幕底部。
  val sheet = style.id == "framed_sheet"
  val framePx = with(LocalDensity.current) { 8.dp.toPx() }
  val sheetShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
  // 其余风格：标题栏就是页面底色
  val headerFill = cs.background
  val pageFill = cs.background
  // 卡片带描边或比底色更深的风格，标题下画一条细线把两区分开；
  // 卡片靠明度分层、没有描边的风格不画线，和卡片的做法保持一致。「套框白纸」靠白纸本身分隔，也不要线。
  val showRule = !sheet && (look == CardLook.BORDERED || look == CardLook.SUNK)
  val rulePx = with(LocalDensity.current) { 1.dp.toPx() }
  val bounce = rememberBounceState()
  val maxBouncePx = with(LocalDensity.current) { 72.dp.toPx() }
  // 标题栏到内容的距离：所有页面统一，数值随风格的疏密走
  val holdPx = with(LocalDensity.current) { style.headerGap.toPx() }
  val alpha = headerScrimAlpha ?: 1f

  // 标题高度必须在排版阶段就量出来，再据此给内容定顶部内边距：
  // 靠 onSizeChanged 回写状态的话，新页面第一帧会按 0 高度排版，内容会先顶上去再落下来。
  SubcomposeLayout(modifier.fillMaxSize()) { constraints ->
    val headerPlaceables = subcompose(HeaderSlot) {
      Box(
        Modifier
          .fillMaxWidth()
          .drawBehind {
            // 标题栏铺自己的底色，只到自身高度为止
            val bottom = size.height
            drawRect(headerFill.copy(alpha = alpha))
            if (showRule) {
              drawLine(
                color = cs.outlineVariant,
                start = Offset(0f, bottom),
                end = Offset(size.width, bottom),
                strokeWidth = rulePx,
              )
            }
            // 标题栏下方再垫一段「页面底色」，高度正好是标题到内容的间距。
            // 内容上滑回弹时会被整块往上推，有这段垫底就不会从标题栏底下露出来；
            // 垫的是页面底色，所以和下面的内容区是同一块颜色，看不出接缝。
            drawRect(pageFill.copy(alpha = alpha), size = Size(size.width, holdPx), topLeft = Offset(0f, bottom))
          },
      ) {
        header()
      }
    }.map { it.measure(constraints.copy(minHeight = 0)) }

    val headerHeight = headerPlaceables.maxOfOrNull { it.height } ?: 0
    // 白纸从标题栏下方留一格框宽处开始；纸内的内容再留一格内边距
    val sheetTopDp = (headerHeight + framePx).toDp()
    val topInset = (headerHeight + (if (sheet) framePx else 0f) + holdPx).toDp()

    val contentPlaceables = subcompose(ContentSlot) {
      Box(
        Modifier
          .fillMaxSize()
          .then(if (enableBounce) Modifier.bounceScroll(bounce, maxBouncePx) else Modifier),
      ) {
        if (sheet) {
          // 白纸填满内容区，顶到标题栏下方开始；左右不出框，所以不再加横向内边距
          Box(
            Modifier
              .fillMaxSize()
              .padding(top = sheetTopDp)
              .clip(sheetShape)
              .background(cs.surface)
              .border(1.dp, cs.outlineVariant, sheetShape),
          )
        }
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

/** 标题栏已固定为实底，滚动进度不再参与绘制；保留函数名，各页面的调用不用改。 */
fun headerProgressForPx(px: Int): Float = 0f

fun headerProgressForList(state: LazyListState): Float = 0f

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
