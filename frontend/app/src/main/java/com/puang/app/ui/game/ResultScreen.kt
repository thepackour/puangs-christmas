package com.puang.app.ui.game

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.puang.app.R
import com.puang.app.ui.theme.DesignButton
import com.puang.app.ui.theme.DesignScope
import com.puang.app.ui.theme.DesignScreen
import com.puang.app.ui.theme.DesignText
import com.puang.app.ui.theme.Navy
import com.puang.app.ui.theme.PuangAvatar

/** Mockup positions (result_com.png), in mockup pixels. WINNER, the podium and the rank boxes are in the background. */
private const val RANK_X = 1209f
private val RANK_Y = floatArrayOf(207f, 336f, 464f, 593f)
private const val RANK_W = 599f
private const val RANK_H = 103f

/** Where 1st, 2nd and 3rd stand on the podium: middle x and feet y. */
private val PODIUM = arrayOf(590f to 680f, 290f to 752f, 930f to 762f)

/** Puang on the podium: the sprite frame (192×224) at 0.85 of its size. */
private const val PODIUM_W = 163f
private const val PODIUM_H = 190f

/**
 * Result screen shown over the game once everyone is ranked, laid out like the result mockup:
 * the top 3 stand on the podium, the rank list is on the right, Replay at the bottom
 * and the exit icon (or the system back button) leaves the room.
 */
@Composable
fun ResultScreen(
    state: GameUiState,
    onReplayClick: () -> Unit,
    onLeaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ranking = state.room.ranking
    val myRank = state.myUserId?.let { state.room.rankOf(it) }

    DesignScreen(background = R.drawable.bg_result, modifier = modifier) {
        DesignButton(R.drawable.ic_exit, x = 41f, y = 42f, contentDescription = "Leave room", onClick = onLeaveClick)

        DesignText(
            when {
                myRank == 1 -> "You win!"
                myRank != null -> "You finished ${ordinal(myRank)}"
                else -> "Game over"
            },
            x = 100f, y = 340f, w = 1000f, h = 70f, size = 48f,
        )

        ranking.take(PODIUM.size).forEachIndexed { i, userId ->
            val (centerX, feetY) = PODIUM[i]
            PuangAvatar(
                colorIndex = state.colorOf(userId),
                modifier = Modifier.place(centerX - PODIUM_W / 2f, feetY - PODIUM_H, PODIUM_W, PODIUM_H),
            )
        }

        ranking.take(RANK_Y.size).forEachIndexed { i, userId ->
            RankRow(
                place = i + 1,
                name = state.nameOf(userId) + if (userId == state.myUserId) " (You)" else "",
                colorIndex = state.colorOf(userId),
                y = RANK_Y[i],
            )
        }

        DesignButton(
            R.drawable.btn_replay, x = 693f, y = 903f,
            contentDescription = "Replay",
            onClick = onReplayClick,
            enabled = !state.replaying,
        )
        if (state.replaying) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.place(1250f, 950f, 56f, 56f))
        }
    }
}

/** One rank box: "1st", the player's Puang and name. */
@Composable
private fun DesignScope.RankRow(place: Int, name: String, colorIndex: Int, y: Float) {
    DesignText(ordinal(place), x = RANK_X + 30f, y = y, w = 110f, h = RANK_H, size = 40f, color = Navy, align = TextAlign.Start)
    PuangAvatar(colorIndex = colorIndex, modifier = Modifier.place(RANK_X + 140f, y + 8f, 80f, 87f))
    DesignText(name, x = RANK_X + 235f, y = y, w = 340f, h = RANK_H, size = 38f, color = Navy, align = TextAlign.Start)
}
