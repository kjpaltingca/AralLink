package com.it342g02.groupname.thedownfallofusall.arallink.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.it342g02.groupname.thedownfallofusall.arallink.AralLinkApp
import com.it342g02.groupname.thedownfallofusall.arallink.remote.ApiException
import com.it342g02.groupname.thedownfallofusall.arallink.remote.ExplanationDto
import com.it342g02.groupname.thedownfallofusall.arallink.remote.LessonDto
import com.it342g02.groupname.thedownfallofusall.arallink.remote.ProgressDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LearningState(
    val loading: Boolean = true,
    val lessons: List<LessonDto> = emptyList(),
    val progress: ProgressDto? = null,
    val error: String? = null,
    val sessionExpired: Boolean = false,
    val expiredDetail: String? = null,
)

data class PracticeState(
    val lesson: LessonDto? = null,
    val selected: Int? = null,
    val submitting: Boolean = false,
    val result: ExplanationDto? = null,
    val error: String? = null,
)

/** Lessons, progress and the practice question the student is working on. */
class LearningViewModel(application: Application) : AndroidViewModel(application) {
    private val api = (application as AralLinkApp).api

    private val _state = MutableStateFlow(LearningState())
    val state: StateFlow<LearningState> = _state.asStateFlow()

    private val _practice = MutableStateFlow(PracticeState())
    val practice: StateFlow<PracticeState> = _practice.asStateFlow()

    private var refreshJob: Job? = null

    /** Called whenever the signed-in screens appear, so a returning student never sees a stale "session ended". */
    fun start() {
        _state.update { it.copy(sessionExpired = false) }
        refresh()
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _state.update { it.copy(loading = it.lessons.isEmpty(), error = null) }
            try {
                val (lessons, progress) = coroutineScope {
                    val lessonsRequest = async { api.lessons() }
                    val progressRequest = async { api.progress() }
                    lessonsRequest.await() to progressRequest.await()
                }
                _state.update { it.copy(loading = false, lessons = lessons, progress = progress, error = null) }
            } catch (e: ApiException) {
                _state.update { it.copy(loading = false, error = e.message, sessionExpired = e.isUnauthorized, expiredDetail = "${e.path} ${e.status}") }
            }
        }
    }

    fun openLesson(lesson: LessonDto) {
        _practice.value = PracticeState(lesson = lesson)
    }

    fun select(choice: Int) {
        _practice.update { if (it.result == null && !it.submitting) it.copy(selected = choice) else it }
    }

    fun tryAgain() {
        _practice.update { it.copy(selected = null, result = null, error = null) }
    }

    /** Sends the chosen answer; the website checks it, saves it for the teacher and replies with feedback. */
    fun submit() {
        val current = _practice.value
        val lesson = current.lesson ?: return
        val choice = current.selected ?: return
        if (current.submitting || current.result != null) return
        viewModelScope.launch {
            _practice.update { it.copy(submitting = true, error = null) }
            try {
                val result = api.practice(lesson.id, choice)
                _practice.update { it.copy(submitting = false, result = result) }
                refresh() // pick up the new progress, stars and badges
            } catch (e: ApiException) {
                _practice.update { it.copy(submitting = false, error = e.message) }
                if (e.isUnauthorized) _state.update { it.copy(sessionExpired = true, expiredDetail = "${e.path} ${e.status}") }
            }
        }
    }
}
