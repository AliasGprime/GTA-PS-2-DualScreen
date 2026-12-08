package sacompanion.pda.domain

import kotlinx.coroutines.flow.Flow

/** Anything that can supply live [GameState]. The UI depends only on this. */
interface GameStateSource {
    val state: Flow<GameState>
}
