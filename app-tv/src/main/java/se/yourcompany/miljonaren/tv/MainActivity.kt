package se.yourcompany.miljonaren.tv

import android.os.Bundle
import java.text.DateFormat
import java.util.Date
import kotlin.random.Random
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.collectLatest
import se.yourcompany.miljonaren.core.audio.GameMusicTrack
import se.yourcompany.miljonaren.core.audio.MediaPlayerGameMusicPlayer
import se.yourcompany.miljonaren.core.audio.SoundPoolGameAudioPlayer
import se.yourcompany.miljonaren.core.ui.focusOnAppear
import se.yourcompany.miljonaren.domain.model.Difficulty
import se.yourcompany.miljonaren.domain.model.FlaggedQuestion
import se.yourcompany.miljonaren.domain.model.LifelineType
import se.yourcompany.miljonaren.domain.usecase.SUPPORTED_ROUND_COUNTS
import se.yourcompany.miljonaren.core.navigation.AppRoutes
import se.yourcompany.miljonaren.feature.gameplay.GameplayOptionState
import se.yourcompany.miljonaren.feature.gameplay.GameplayOptionUiState
import se.yourcompany.miljonaren.feature.gameplay.GameplayPlayerUiState
import se.yourcompany.miljonaren.feature.gameplay.AudienceVoteUiState
import se.yourcompany.miljonaren.feature.gameplay.LifelineAdviceUiState
import se.yourcompany.miljonaren.feature.gameplay.GameplayScreen
import se.yourcompany.miljonaren.feature.gameplay.GameplayUiState
import se.yourcompany.miljonaren.feature.history.HistoryGameItemUiState
import se.yourcompany.miljonaren.feature.history.HistoryPlayerItemUiState
import se.yourcompany.miljonaren.feature.history.HistoryScreen
import se.yourcompany.miljonaren.feature.history.HistoryUiState
import se.yourcompany.miljonaren.feature.home.HomeUiState
import se.yourcompany.miljonaren.feature.home.HomeScreen
import se.yourcompany.miljonaren.feature.playersetup.KnownPlayerUiState
import se.yourcompany.miljonaren.feature.playersetup.PlayerSetupUiState
import se.yourcompany.miljonaren.feature.playersetup.QuestionThemeUiState
import se.yourcompany.miljonaren.feature.playersetup.PlayerSetupScreen
import se.yourcompany.miljonaren.feature.results.ResultsPlayerUiState
import se.yourcompany.miljonaren.feature.results.ResultsReviewItemUiState
import se.yourcompany.miljonaren.feature.results.ResultsReviewPlayerUiState
import se.yourcompany.miljonaren.feature.results.ResultsReviewScreen
import se.yourcompany.miljonaren.feature.results.ResultsReviewUiState
import se.yourcompany.miljonaren.feature.results.ResultsScreen
import se.yourcompany.miljonaren.feature.results.ResultsUiState
import se.yourcompany.miljonaren.feature.settings.SettingsScreen
import se.yourcompany.miljonaren.feature.settings.SettingsUiState
import se.yourcompany.miljonaren.tv.game.AnswerFeedback
import se.yourcompany.miljonaren.tv.game.GameViewModel
import se.yourcompany.miljonaren.tv.game.GameViewModelFactory
import se.yourcompany.miljonaren.tv.history.HistoryViewModel
import se.yourcompany.miljonaren.tv.history.HistoryViewModelFactory
import se.yourcompany.miljonaren.tv.settings.SettingsViewModel
import se.yourcompany.miljonaren.tv.settings.SettingsViewModelFactory

private const val TIMER_URGENT_THRESHOLD_MS = 10_000L
private const val QUESTION_TIME_LIMIT_MS = 30_000L

private fun initialPlayerNames(remembered: List<String>, defaults: List<String>): List<String> =
    if (remembered.isNotEmpty()) remembered.take(4) else defaults.take(2)

internal fun shuffledPlayerOrder(
    playerNames: List<String>,
    random: Random = Random.Default
): List<String> = playerNames.shuffled(random)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MillionaireTvRoot()
        }
    }
}

@Composable
private fun MillionaireTvRoot() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var appStarted by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    val gameViewModelFactory = remember(context) {
        GameViewModelFactory(context.applicationContext)
    }
    val historyViewModelFactory = remember(context) {
        HistoryViewModelFactory(context.applicationContext)
    }
    val settingsViewModelFactory = remember(context) {
        SettingsViewModelFactory(context.applicationContext)
    }
    val audioPlayer = remember(context) {
        SoundPoolGameAudioPlayer(context.applicationContext)
    }
    val musicPlayer = remember(context) {
        MediaPlayerGameMusicPlayer(context.applicationContext)
    }
    val gameViewModel: GameViewModel = viewModel(factory = gameViewModelFactory)
    val historyViewModel: HistoryViewModel = viewModel(factory = historyViewModelFactory)
    val settingsViewModel: SettingsViewModel = viewModel(factory = settingsViewModelFactory)
    val uiState by gameViewModel.uiState.collectAsState()
    val historyState by historyViewModel.state.collectAsState()
    val settingsState by settingsViewModel.state.collectAsState()
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> appStarted = true
                Lifecycle.Event.ON_STOP -> {
                    appStarted = false
                    gameViewModel.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val soundEnabled by rememberUpdatedState(settingsState.soundEnabled)
    val shouldPlayMusic = settingsState.musicEnabled && appStarted && uiState.result == null
    val musicTrack = if (uiState.session?.tieBreak != null) {
        GameMusicTrack.TIEBREAK
    } else {
        GameMusicTrack.GAMEPLAY
    }
    val shouldDuckMusic = uiState.advice != null || uiState.answerLocked
    val defaultPlayerNames = listOf(
        stringResource(id = R.string.default_player_name, 1),
        stringResource(id = R.string.default_player_name, 2),
        stringResource(id = R.string.default_player_name, 3),
        stringResource(id = R.string.default_player_name, 4)
    )
    val minPlayersValidationError = stringResource(id = R.string.player_setup_validation_min_one)
    var selectedThemeId by remember(gameViewModel) {
        mutableStateOf(
            settingsState.lastThemeId.takeIf { id ->
                gameViewModel.questionThemes.any { it.id == id }
            } ?: gameViewModel.defaultQuestionThemeId
        )
    }
    var roundCount by remember {
        mutableIntStateOf(settingsState.lastRoundCount.takeIf { it in SUPPORTED_ROUND_COUNTS } ?: 5)
    }
    var timerEnabled by remember { mutableStateOf(settingsState.lastTimerEnabled) }
    var showDiscardConfirmation by remember { mutableStateOf(false) }
    var showClearHistoryConfirmation by remember { mutableStateOf(false) }
    var showClearFlaggedConfirmation by remember { mutableStateOf(false) }
    var flaggedQuestionFeedback by remember { mutableStateOf<String?>(null) }
    var playerNames by remember {
        mutableStateOf(initialPlayerNames(settingsState.lastPlayerNames, defaultPlayerNames))
    }
    var playerSetupError by remember { mutableStateOf<String?>(null) }

    fun toggleKnownPlayer(name: String) {
        val existingIndex = playerNames.indexOfFirst { it.trim().equals(name, ignoreCase = true) }
        if (existingIndex >= 0) {
            playerNames = playerNames.filterIndexed { index, _ -> index != existingIndex }
        } else if (playerNames.size < 4) {
            playerNames = playerNames + name
        }
    }

    fun addBlankPlayer() {
        if (playerNames.size < 4) {
            playerNames = playerNames + ""
        }
    }

    fun removePlayerAt(index: Int) {
        if (index in playerNames.indices) {
            playerNames = playerNames.filterIndexed { i, _ -> i != index }
        }
    }

    fun resetPlayerSetupForm() {
        val rememberedNames = settingsState.lastPlayerNames
        selectedThemeId = settingsState.lastThemeId.takeIf { id ->
            gameViewModel.questionThemes.any { it.id == id }
        } ?: gameViewModel.defaultQuestionThemeId
        roundCount = settingsState.lastRoundCount.takeIf { it in SUPPORTED_ROUND_COUNTS } ?: 5
        timerEnabled = settingsState.lastTimerEnabled
        playerNames = initialPlayerNames(rememberedNames, defaultPlayerNames)
        playerSetupError = null
    }

    val knownPlayerChips = settingsState.knownPlayerNames.map { name ->
        val selected = playerNames.any { it.trim().equals(name, ignoreCase = true) }
        KnownPlayerUiState(
            name = name,
            isSelected = selected,
            isEnabled = selected || playerNames.size < 4
        )
    }
    val playerSetupState = PlayerSetupUiState(
        title = stringResource(id = R.string.player_setup_title),
        playerNameLabels = List(playerNames.size) { index ->
            stringResource(id = R.string.player_setup_player_label, index + 1)
        },
        backButtonLabel = stringResource(id = R.string.player_setup_back),
        startButtonLabel = stringResource(id = R.string.player_setup_start),
        themeLabel = stringResource(id = R.string.player_setup_theme),
        themes = gameViewModel.questionThemes.map { QuestionThemeUiState(it.id, it.nameSv) },
        selectedThemeId = selectedThemeId,
        roundsLabel = stringResource(id = R.string.player_setup_rounds),
        roundCount = roundCount,
        timerLabel = stringResource(id = R.string.player_setup_timer),
        timerOffLabel = stringResource(id = R.string.player_setup_timer_off),
        timerOnLabel = stringResource(id = R.string.player_setup_timer_on),
        timerEnabled = timerEnabled,
        playerCount = playerNames.size,
        names = playerNames,
        validationError = playerSetupError,
        knownPlayersLabel = stringResource(id = R.string.player_setup_known_players),
        knownPlayers = knownPlayerChips,
        addPlayerLabel = stringResource(id = R.string.player_setup_add_player),
        removePlayerLabel = stringResource(id = R.string.player_setup_remove_player),
        shuffleOrderLabel = stringResource(id = R.string.player_setup_shuffle_order)
    )

    DisposableEffect(audioPlayer) {
        onDispose {
            audioPlayer.release()
        }
    }

    DisposableEffect(musicPlayer) {
        onDispose {
            musicPlayer.release()
        }
    }

    LaunchedEffect(shouldPlayMusic) {
        if (shouldPlayMusic) musicPlayer.start() else musicPlayer.stop()
    }

    LaunchedEffect(musicTrack) {
        musicPlayer.setTrack(musicTrack)
    }

    LaunchedEffect(shouldDuckMusic) {
        musicPlayer.setDucked(shouldDuckMusic)
    }

    LaunchedEffect(gameViewModel) {
        gameViewModel.audioEvents.collectLatest { soundEffect ->
            if (soundEnabled) audioPlayer.play(soundEffect)
        }
    }

    LaunchedEffect(uiState.result) {
        if (uiState.result != null) {
            navController.navigate(AppRoutes.RESULTS) {
                launchSingleTop = true
            }
        }
    }

    fun openPlayerSetup() {
        resetPlayerSetupForm()
        navController.navigate(AppRoutes.PLAYER_SETUP) { launchSingleTop = true }
    }

    if (showDiscardConfirmation) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirmation = false },
            title = { Text(stringResource(id = R.string.home_discard_title)) },
            text = { Text(stringResource(id = R.string.home_discard_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirmation = false
                    flaggedQuestionFeedback = null
                    gameViewModel.restartGame()
                }) { Text(stringResource(id = R.string.home_quit_game)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardConfirmation = false },
                    modifier = Modifier.focusOnAppear()
                ) {
                    Text(stringResource(id = R.string.home_discard_cancel))
                }
            }
        )
    }

    if (showClearHistoryConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirmation = false },
            title = { Text(stringResource(id = R.string.settings_clear_title)) },
            text = { Text(stringResource(id = R.string.settings_clear_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showClearHistoryConfirmation = false
                    settingsViewModel.clearHistory()
                }) { Text(stringResource(id = R.string.settings_clear_confirm)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearHistoryConfirmation = false },
                    modifier = Modifier.focusOnAppear()
                ) {
                    Text(stringResource(id = R.string.home_discard_cancel))
                }
            }
        )
    }

    if (showClearFlaggedConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearFlaggedConfirmation = false },
            title = { Text(stringResource(id = R.string.settings_clear_flagged_title)) },
            text = { Text(stringResource(id = R.string.settings_clear_flagged_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showClearFlaggedConfirmation = false
                    settingsViewModel.clearFlaggedQuestions()
                }) { Text(stringResource(id = R.string.settings_clear_flagged_confirm)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearFlaggedConfirmation = false },
                    modifier = Modifier.focusOnAppear()
                ) {
                    Text(stringResource(id = R.string.home_discard_cancel))
                }
            }
        )
    }

    NavHost(
        navController = navController,
        startDestination = AppRoutes.HOME
    ) {
        composable(AppRoutes.HOME) {
            val pausedQuestion = uiState.currentQuestion
            val pausedSession = uiState.session
            val questionFlaggedMessage = stringResource(id = R.string.home_question_flagged)
            val questionAlreadyFlaggedMessage = stringResource(id = R.string.home_question_already_flagged)
            val pausedThemeName = uiState.themeId?.let { id ->
                gameViewModel.questionThemes.firstOrNull { it.id == id }?.nameSv
            } ?: gameViewModel.questionThemes.firstOrNull { it.id == gameViewModel.defaultQuestionThemeId }?.nameSv
            val pausedRoundLabel = pausedSession?.let { session ->
                val tieBreak = session.tieBreak
                if (tieBreak != null) {
                    stringResource(id = R.string.gameplay_tiebreak_round, tieBreak.round)
                } else {
                    stringResource(id = R.string.gameplay_round, session.currentRound, session.maxRounds)
                }
            }
            val pausedSummary = if (uiState.isPaused && pausedThemeName != null && pausedRoundLabel != null) {
                stringResource(id = R.string.home_paused_summary, pausedThemeName, pausedRoundLabel)
            } else null
            val pausedScores = if (uiState.isPaused && pausedSession != null) {
                pausedSession.players.map { player ->
                    stringResource(id = R.string.gameplay_player_score, player.name, player.score)
                }.joinToString(" · ")
            } else null
            HomeScreen(
                state = HomeUiState(
                    title = stringResource(id = R.string.app_name),
                    subtitle = stringResource(id = R.string.home_subtitle),
                    primaryActionLabel = if (uiState.isPaused) null else stringResource(id = R.string.home_start_game),
                    historyActionLabel = stringResource(id = R.string.home_history),
                    settingsActionLabel = stringResource(id = R.string.home_settings),
                    resumeActionLabel = if (uiState.isPaused) stringResource(id = R.string.home_resume) else null,
                    reportActionLabel = if (uiState.isPaused && pausedQuestion != null) {
                        stringResource(id = R.string.home_report_question)
                    } else null,
                    quitActionLabel = if (uiState.isPaused) stringResource(id = R.string.home_quit_game) else null,
                    pausedGameTitle = pausedSummary,
                    pausedGameDetail = pausedScores,
                    flagMessage = flaggedQuestionFeedback
                ),
                onStartGame = { openPlayerSetup() },
                onOpenHistory = {
                    navController.navigate(AppRoutes.HISTORY) {
                        launchSingleTop = true
                    }
                },
                onOpenSettings = {
                    navController.navigate(AppRoutes.SETTINGS) { launchSingleTop = true }
                },
                onResumeGame = {
                    flaggedQuestionFeedback = null
                    gameViewModel.resumeGame()
                    navController.navigate(AppRoutes.GAMEPLAY) { launchSingleTop = true }
                },
                onReportQuestion = {
                    val question = pausedQuestion
                    if (question != null) {
                        val added = settingsViewModel.flagQuestion(
                            FlaggedQuestion(
                                questionId = question.id,
                                category = question.category,
                                textSv = question.textSv,
                                flaggedAtEpochMs = System.currentTimeMillis()
                            )
                        )
                        flaggedQuestionFeedback = if (added) {
                            questionFlaggedMessage
                        } else {
                            questionAlreadyFlaggedMessage
                        }
                    }
                },
                onQuitGame = { showDiscardConfirmation = true }
            )
        }

        composable(AppRoutes.SETTINGS) {
            SettingsScreen(
                state = SettingsUiState(
                    title = stringResource(id = R.string.settings_title),
                    soundLabel = stringResource(id = R.string.settings_sound),
                    soundOnLabel = stringResource(id = R.string.settings_sound_on),
                    soundOffLabel = stringResource(id = R.string.settings_sound_off),
                    soundEnabled = settingsState.soundEnabled,
                    musicLabel = stringResource(id = R.string.settings_music),
                    musicOnLabel = stringResource(id = R.string.settings_sound_on),
                    musicOffLabel = stringResource(id = R.string.settings_sound_off),
                    musicEnabled = settingsState.musicEnabled,
                    historyLabel = stringResource(id = R.string.settings_history_limit),
                    historyLimit = settingsState.historyLimit,
                    clearLabel = stringResource(id = R.string.settings_clear_history),
                    flaggedLabel = stringResource(
                        id = R.string.settings_flagged_questions,
                        settingsState.flaggedQuestions.size
                    ),
                    flaggedEmptyLabel = stringResource(id = R.string.settings_no_flagged_questions),
                    flaggedItems = settingsState.flaggedQuestions.map { flagged ->
                        stringResource(
                            id = R.string.settings_flagged_item,
                            flagged.questionId,
                            flagged.category,
                            flagged.textSv
                        )
                    },
                    clearFlaggedLabel = stringResource(id = R.string.settings_clear_flagged),
                    backLabel = stringResource(id = R.string.player_setup_back),
                    isBusy = settingsState.isBusy,
                    error = if (settingsState.hasError) stringResource(id = R.string.settings_error) else null
                ),
                onSoundChanged = settingsViewModel::setSoundEnabled,
                onMusicChanged = settingsViewModel::setMusicEnabled,
                onHistoryLimitChanged = settingsViewModel::setHistoryLimit,
                onClearHistory = { showClearHistoryConfirmation = true },
                onClearFlagged = { showClearFlaggedConfirmation = true },
                onBack = { navController.popBackStack() }
            )
        }

        composable(AppRoutes.HISTORY) {
            LaunchedEffect(Unit) {
                historyViewModel.loadHistory()
            }

            val dateFormat = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            val historyUiState = HistoryUiState(
                title = stringResource(id = R.string.history_title),
                backLabel = stringResource(id = R.string.history_back),
                loadingLabel = stringResource(id = R.string.history_loading),
                emptyLabel = stringResource(id = R.string.history_empty_state),
                errorLabel = if (historyState.hasError) stringResource(id = R.string.history_error) else null,
                isLoading = historyState.isLoading,
                games = historyState.games.map { game ->
                    val winnerName = game.winnerName
                    val headline = if (game.isTie) {
                        if (winnerName.isNullOrBlank()) stringResource(id = R.string.history_tie)
                        else stringResource(id = R.string.history_tie_named, winnerName)
                    } else {
                        stringResource(
                            id = R.string.history_winner,
                            game.winnerName ?: "-"
                        )
                    }
                    val details = stringResource(
                        id = R.string.history_players_rounds,
                        game.totalPlayers,
                        game.totalRounds,
                        dateFormat.format(Date(game.completedAtEpochMs))
                    )
                    HistoryGameItemUiState(
                        sessionId = game.sessionId,
                        title = headline,
                        subtitle = details,
                        isSelected = game.sessionId == historyState.selectedSessionId
                    )
                },
                selectedResults = historyState.selectedResults.map { result ->
                    HistoryPlayerItemUiState(
                        rowLabel = stringResource(
                            id = R.string.history_result_row,
                            result.placement,
                            result.playerName,
                            result.score
                        )
                    )
                }
            )

            HistoryScreen(
                state = historyUiState,
                onBack = { navController.popBackStack() },
                onSelectGame = { sessionId ->
                    historyViewModel.selectSession(sessionId)
                }
            )
        }

        composable(AppRoutes.PLAYER_SETUP) {
            PlayerSetupScreen(
                state = playerSetupState,
                onPlayerNameChanged = { index, newName ->
                    playerNames = playerNames.mapIndexed { i, existing ->
                        if (i == index) newName else existing
                    }
                },
                onKnownPlayerToggled = { name -> toggleKnownPlayer(name) },
                onAddPlayer = { addBlankPlayer() },
                onRemovePlayer = { index -> removePlayerAt(index) },
                onShuffleOrder = { playerNames = shuffledPlayerOrder(playerNames) },
                onThemeChanged = { selectedThemeId = it },
                onRoundCountChanged = { roundCount = it },
                onTimerEnabledChanged = { timerEnabled = it },
                onStartGame = {
                    val selectedNames = playerNames.mapIndexed { index, name ->
                        name.trim().ifBlank {
                            defaultPlayerNames.getOrElse(index) { "Spelare ${index + 1}" }
                        }
                    }

                    if (selectedNames.isEmpty()) {
                        playerSetupError = minPlayersValidationError
                        return@PlayerSetupScreen
                    }

                    playerSetupError = null
                    val knownNames = selectedNames.filterNot { name ->
                        defaultPlayerNames.any { it == name }
                    }
                    settingsViewModel.rememberGameSetup(
                        playerNames = selectedNames,
                        roundCount = roundCount,
                        timerEnabled = timerEnabled,
                        themeId = selectedThemeId,
                        knownNames = knownNames
                    )
                    gameViewModel.startGame(selectedNames, roundCount, timerEnabled, selectedThemeId)
                    if (gameViewModel.uiState.value.result != null) {
                        navController.navigate(AppRoutes.RESULTS) {
                            launchSingleTop = true
                        }
                    } else {
                        navController.navigate(AppRoutes.GAMEPLAY) {
                            launchSingleTop = true
                        }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(AppRoutes.GAMEPLAY) {
            val pauseAndGoHome: () -> Unit = {
                flaggedQuestionFeedback = null
                gameViewModel.pauseGame()
                navController.navigate(AppRoutes.HOME) {
                    popUpTo(AppRoutes.HOME) { inclusive = false }
                    launchSingleTop = true
                }
            }
            BackHandler(onBack = pauseAndGoHome)
            val activeSession = uiState.session
            val activeQuestion = uiState.currentQuestion
            if (activeSession == null || activeQuestion == null) {
                Text(text = stringResource(id = R.string.gameplay_empty_state))
            } else {
                val answerFeedback = when (uiState.answerFeedback) {
                    AnswerFeedback.CORRECT -> stringResource(id = R.string.gameplay_feedback_correct)
                    AnswerFeedback.WRONG -> stringResource(id = R.string.gameplay_feedback_wrong)
                    AnswerFeedback.TIMEOUT -> stringResource(id = R.string.gameplay_feedback_timeout)
                    null -> null
                }
                val isAnswerCorrect = when (uiState.answerFeedback) {
                    AnswerFeedback.CORRECT -> true
                    AnswerFeedback.WRONG -> false
                    AnswerFeedback.TIMEOUT -> false
                    null -> null
                }
                val difficultyLabel = when (activeQuestion.difficulty) {
                    Difficulty.EASY -> stringResource(id = R.string.difficulty_easy)
                    Difficulty.MEDIUM -> stringResource(id = R.string.difficulty_medium)
                    Difficulty.HARD -> stringResource(id = R.string.difficulty_hard)
                }
                val questionMetaLabel = stringResource(
                    id = R.string.gameplay_question_meta,
                    activeQuestion.category,
                    difficultyLabel
                )
                val tieBreak = activeSession.tieBreak
                val roundPips = if (tieBreak != null) {
                    List(3) { index -> index < tieBreak.round }
                } else {
                    List(activeSession.maxRounds) { index -> index < activeSession.currentRound }
                }
                val finalRoundLabel = if (tieBreak == null && activeSession.currentRound == activeSession.maxRounds) {
                    stringResource(id = R.string.gameplay_final_round)
                } else null
                val isFirstPlayerOfRound = activeSession.activePlayer.id == activeSession.players.first().id
                val turnIntroLabel = when {
                    tieBreak != null -> stringResource(
                        id = R.string.gameplay_turn_intro_tiebreak,
                        tieBreak.round,
                        activeSession.activePlayer.name
                    )
                    activeSession.currentRound > 1 && isFirstPlayerOfRound -> stringResource(
                        id = R.string.gameplay_turn_intro_round,
                        activeSession.currentRound,
                        activeSession.activePlayer.name
                    )
                    else -> stringResource(
                        id = R.string.gameplay_turn_intro,
                        activeSession.activePlayer.name
                    )
                }
                val timerProgress = uiState.remainingTimerMs?.let {
                    (it / QUESTION_TIME_LIMIT_MS.toFloat()).coerceIn(0f, 1f)
                }
                val lifelinesBlocked = uiState.answerLocked || uiState.advice != null || uiState.isTurnIntroVisible

                val gameplayState = GameplayUiState(
                    roundLabel = tieBreak?.let { tie ->
                        stringResource(id = R.string.gameplay_tiebreak_round, tie.round)
                    } ?: stringResource(id = R.string.gameplay_round, activeSession.currentRound, activeSession.maxRounds),
                    turnLabel = stringResource(
                        id = R.string.gameplay_turn,
                        activeSession.activePlayer.name
                    ),
                    turnIntroLabel = turnIntroLabel,
                    isTurnIntroVisible = uiState.isTurnIntroVisible,
                    turnColorIndex = activeSession.currentPlayerIndex,
                    roundPips = roundPips,
                    finalRoundLabel = finalRoundLabel,
                    timerLabel = uiState.remainingTimerMs?.let {
                        stringResource(id = R.string.gameplay_timer, ((it + 999L) / 1000L).toInt())
                    },
                    timerProgress = timerProgress,
                    isTimerUrgent = uiState.remainingTimerMs?.let { it <= TIMER_URGENT_THRESHOLD_MS } ?: false,
                    players = activeSession.players.mapIndexed { index, player ->
                        val eliminated = tieBreak?.remainingPlayerIds?.contains(player.id) == false
                        GameplayPlayerUiState(
                            label = stringResource(
                                id = if (eliminated) {
                                    R.string.gameplay_player_score_eliminated
                                } else {
                                    R.string.gameplay_player_score
                                },
                                player.name,
                                player.score
                            ),
                            isActive = player.id == activeSession.activePlayer.id,
                            colorIndex = index,
                            score = player.score,
                            isEliminated = eliminated,
                            stateDescription = when {
                                eliminated -> stringResource(id = R.string.gameplay_player_state_eliminated)
                                player.id == activeSession.activePlayer.id ->
                                    stringResource(id = R.string.gameplay_player_state_active)
                                else -> null
                            }
                        )
                    },
                    fiftyFiftyLabel = stringResource(id = R.string.gameplay_lifeline_fifty_fifty),
                    isFiftyFiftyAvailable = !lifelinesBlocked &&
                        !activeSession.hasUsedLifeline(
                            playerId = activeSession.activePlayer.id,
                            lifelineType = LifelineType.FIFTY_FIFTY
                        ),
                    audienceLabel = stringResource(id = R.string.gameplay_lifeline_audience),
                    isAudienceAvailable = !lifelinesBlocked &&
                        !activeSession.hasUsedLifeline(activeSession.activePlayer.id, LifelineType.AUDIENCE),
                    friendLabel = stringResource(id = R.string.gameplay_lifeline_friend),
                    isFriendAvailable = !lifelinesBlocked &&
                        !activeSession.hasUsedLifeline(activeSession.activePlayer.id, LifelineType.PHONE_A_FRIEND),
                    advice = uiState.advice?.let { advice ->
                        val isAudience = advice.type == LifelineType.AUDIENCE
                        val suggested = activeQuestion.options.first { it.id == advice.suggestedOptionId }
                        LifelineAdviceUiState(
                            title = stringResource(
                                id = if (isAudience) R.string.gameplay_lifeline_audience else R.string.gameplay_lifeline_friend
                            ),
                            message = if (isAudience) null else stringResource(
                                id = R.string.gameplay_advice_friend,
                                suggested.id,
                                suggested.textSv,
                                advice.confidencePercent
                            ),
                            votes = if (isAudience) activeQuestion.options.map { option ->
                                AudienceVoteUiState(option.id, advice.audiencePercentages.getValue(option.id))
                            } else emptyList(),
                            continueLabel = stringResource(id = R.string.gameplay_advice_continue)
                        )
                    },
                    questionMetaLabel = questionMetaLabel,
                    questionLabel = stringResource(
                        id = R.string.gameplay_question,
                        activeQuestion.textSv
                    ),
                    options = activeQuestion.options.map { option ->
                        val visibleByLifeline = uiState.remainingOptionIds?.contains(option.id) ?: true
                        val optionState = when {
                            uiState.answerFeedback == null -> GameplayOptionState.NORMAL
                            option.id == activeQuestion.correctOptionId -> GameplayOptionState.CORRECT
                            option.id == uiState.selectedOptionId -> GameplayOptionState.WRONG
                            else -> GameplayOptionState.DIMMED
                        }
                        val optionStateDescription = when {
                            !visibleByLifeline -> stringResource(id = R.string.gameplay_option_state_hidden)
                            optionState == GameplayOptionState.CORRECT ->
                                stringResource(id = R.string.gameplay_option_state_correct)
                            optionState == GameplayOptionState.WRONG ->
                                stringResource(id = R.string.gameplay_option_state_wrong)
                            optionState == GameplayOptionState.DIMMED ->
                                stringResource(id = R.string.gameplay_option_state_dimmed)
                            else -> null
                        }
                        GameplayOptionUiState(
                            id = option.id,
                            displayText = stringResource(
                                id = R.string.gameplay_option,
                                option.id,
                                option.textSv
                            ),
                            isEnabled = visibleByLifeline,
                            state = optionState,
                            stateDescription = optionStateDescription
                        )
                    },
                    answerFeedback = answerFeedback,
                    correctAnswerLabel = if (uiState.answerFeedback != null) {
                        stringResource(
                            id = R.string.gameplay_correct_answer,
                            activeQuestion.options.first { it.id == activeQuestion.correctOptionId }.textSv
                        )
                    } else null,
                    isAnswerCorrect = isAnswerCorrect,
                    answerLocked = uiState.answerLocked,
                    revealContinueLabel = if (uiState.answerLocked) {
                        stringResource(id = R.string.gameplay_continue_next)
                    } else null,
                    explanationPrefixLabel = if (
                        uiState.answerFeedback != null && !activeQuestion.explanationSv.isNullOrBlank()
                    ) {
                        stringResource(id = R.string.gameplay_explanation_prefix)
                    } else null,
                    explanationLabel = if (uiState.answerFeedback != null) {
                        activeQuestion.explanationSv
                    } else null
                )

                GameplayScreen(
                    state = gameplayState,
                    onUseFiftyFifty = {
                        gameViewModel.useFiftyFifty()
                    },
                    onUseAudience = { gameViewModel.useAdvice(LifelineType.AUDIENCE) },
                    onUseFriend = { gameViewModel.useAdvice(LifelineType.PHONE_A_FRIEND) },
                    onDismissAdvice = { gameViewModel.dismissAdvice() },
                    onPause = pauseAndGoHome,
                    onAdvanceReveal = { gameViewModel.advanceRevealNow() },
                    onAnswerSelected = { selectedOptionId ->
                        gameViewModel.submitAnswer(selectedOptionId)
                    }
                )
            }
        }

        composable(AppRoutes.RESULTS) {
            val navigateHomeFromResults: () -> Unit = {
                gameViewModel.restartGame()
                resetPlayerSetupForm()
                navController.navigate(AppRoutes.HOME) {
                    popUpTo(AppRoutes.HOME) { inclusive = false }
                    launchSingleTop = true
                }
            }
            BackHandler(onBack = navigateHomeFromResults)
            val gameResult = uiState.result
            if (gameResult == null) {
                Text(text = stringResource(id = R.string.results_empty_state))
            } else {
                val stats = uiState.stats
                val statLines = buildList {
                    stats.longestStreak?.let { stat ->
                        add(
                            stringResource(
                                id = R.string.results_stat_streak,
                                stat.playerName,
                                stat.bestStreak
                            )
                        )
                    }
                    stats.fastestAnswer?.let { stat ->
                        val seconds = "%.1f".format(stat.elapsedMs / 1000.0).replace('.', ',')
                        add(
                            stringResource(
                                id = R.string.results_stat_fastest,
                                stat.playerName,
                                seconds
                            )
                        )
                    }
                }
                val rematchNames = uiState.session?.players?.map { it.name }
                    ?: gameResult.rankedPlayers.map { it.name }
                val rematchRounds = uiState.session?.maxRounds ?: 5
                val rematchTimerEnabled = uiState.timerEnabled
                val rematchThemeId = uiState.themeId?.takeIf { id ->
                    gameViewModel.questionThemes.any { it.id == id }
                } ?: gameViewModel.defaultQuestionThemeId

                val resultsState = ResultsUiState(
                    title = stringResource(id = R.string.results_title),
                    isTie = gameResult.isTie,
                    tieLabel = stringResource(id = R.string.results_tie, gameResult.winners.joinToString(", ") { it.name }),
                    winnerLabel = stringResource(
                        id = R.string.results_winner,
                        gameResult.winner?.name ?: "-"
                    ),
                    restartLabel = stringResource(id = R.string.results_restart),
                    rematchLabel = stringResource(id = R.string.results_rematch),
                    reviewLabel = if (uiState.stats.questionOutcomes.isNotEmpty()) {
                        stringResource(id = R.string.results_review)
                    } else null,
                    stats = statLines,
                    players = gameResult.rankedPlayers.map { player ->
                        ResultsPlayerUiState(
                            placement = gameResult.placementOf(player),
                            name = player.name,
                            score = player.score,
                            rowLabel = stringResource(
                                id = R.string.results_score_row,
                                gameResult.placementOf(player),
                                player.name,
                                player.score
                            )
                        )
                    }
                )

                ResultsScreen(
                    state = resultsState,
                    onRematch = {
                        gameViewModel.startGame(
                            playerNames = rematchNames,
                            maxRounds = rematchRounds,
                            timerEnabled = rematchTimerEnabled,
                            themeId = rematchThemeId
                        )
                        if (gameViewModel.uiState.value.result != null) {
                            navController.navigate(AppRoutes.RESULTS) { launchSingleTop = true }
                        } else {
                            navController.navigate(AppRoutes.GAMEPLAY) {
                                popUpTo(AppRoutes.RESULTS) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    },
                    onRestart = { navigateHomeFromResults() },
                    onReview = {
                        navController.navigate(AppRoutes.RESULTS_REVIEW) {
                            launchSingleTop = true
                        }
                    }
                )
            }
        }

        composable(AppRoutes.RESULTS_REVIEW) {
            BackHandler(onBack = { navController.popBackStack() })
            val outcomes = uiState.stats.questionOutcomes
            val rankedPlayers = uiState.result?.rankedPlayers ?: uiState.session?.players.orEmpty()
            val reviewPlayers = rankedPlayers.mapNotNull { player ->
                val missed = outcomes.filter { it.playerId == player.id && !it.isCorrect }
                if (missed.isEmpty()) {
                    null
                } else {
                    ResultsReviewPlayerUiState(
                        headerLabel = stringResource(
                            id = R.string.results_review_player,
                            player.name,
                            missed.size
                        ),
                        items = missed.map { outcome ->
                            ResultsReviewItemUiState(
                                questionLabel = outcome.questionText,
                                answerLabel = if (outcome.isTimeout || outcome.selectedAnswerText == null) {
                                    stringResource(id = R.string.results_review_timeout)
                                } else {
                                    stringResource(
                                        id = R.string.results_review_your_answer,
                                        outcome.selectedAnswerText
                                    )
                                },
                                correctAnswerLabel = stringResource(
                                    id = R.string.results_review_correct_answer,
                                    outcome.correctAnswerText
                                ),
                                explanationLabel = outcome.explanationText?.takeIf { it.isNotBlank() }?.let { explanation ->
                                    stringResource(id = R.string.results_review_explanation, explanation)
                                }
                            )
                        }
                    )
                }
            }
            ResultsReviewScreen(
                state = ResultsReviewUiState(
                    title = stringResource(id = R.string.results_review_title),
                    backLabel = stringResource(id = R.string.results_review_back),
                    emptyLabel = stringResource(id = R.string.results_review_empty),
                    players = reviewPlayers
                ),
                onBack = { navController.popBackStack() }
            )
        }
    }
}
