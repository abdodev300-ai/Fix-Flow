package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ora.OraAiAssistantRepository
import com.example.data.ora.OraAiResult
import com.example.data.ora.OraAnalyticsOverview
import com.example.data.ora.OraImportResult
import com.example.data.ora.OraKnowledgeRepository
import com.example.data.ora.OraLocalDbStatus
import com.example.data.ora.OraScope
import com.example.data.ora.OraSearchFilter
import com.example.data.ora.OraSearchResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OraUiState(
  val isLoading: Boolean = true,
  val scope: OraScope = OraScope.EEE,
  val filter: OraSearchFilter = OraSearchFilter(scope = OraScope.EEE),
  val analytics: OraAnalyticsOverview? = null,
  val searchResult: OraSearchResult? = null,
  val localDbStatus: OraLocalDbStatus = OraLocalDbStatus(),
  val isImporting: Boolean = false,
  val importProgressEee: Int = 0,
  val importProgressNonEee: Int = 0,
  val lastImportResult: OraImportResult? = null,
  val statusMessage: String? = null,
  val aiQuestion: String = "",
  val isAiLoading: Boolean = false,
  val aiResult: OraAiResult? = null,
  val prefilledOrderLabel: String? = null,
)

class OraKnowledgeViewModel(application: Application) : AndroidViewModel(application) {

  val repository = OraKnowledgeRepository(application.applicationContext)
  private val aiRepository = OraAiAssistantRepository()

  private val _uiState = MutableStateFlow(OraUiState())
  val uiState: StateFlow<OraUiState> = _uiState.asStateFlow()

  private var searchJob: Job? = null
  private var hasPrefilledKey: String? = null

  init {
    loadScopeData(OraScope.EEE)
  }

  private fun loadScopeData(scope: OraScope, customFilter: OraSearchFilter? = null) {
    searchJob?.cancel()
    searchJob = viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, scope = scope) }
      val filter = (customFilter ?: OraSearchFilter(scope = scope)).copy(scope = scope)
      val analytics = repository.getAnalytics(scope)
      val result = repository.search(filter)
      val status = repository.getLocalDbStatus()
      _uiState.update {
        it.copy(
          isLoading = false,
          scope = scope,
          filter = filter,
          analytics = analytics,
          searchResult = result,
          localDbStatus = status,
        )
      }
    }
  }

  fun selectScope(scope: OraScope) {
    if (_uiState.value.scope == scope) return
    _uiState.update { it.copy(prefilledOrderLabel = null) }
    loadScopeData(scope, OraSearchFilter(scope = scope))
  }

  fun updateFilter(
    query: String = _uiState.value.filter.query,
    productCategory: String? = _uiState.value.filter.productCategory,
    brand: String? = _uiState.value.filter.brand,
    country: String? = _uiState.value.filter.country,
    repairStatus: String? = _uiState.value.filter.repairStatus,
    repairBarrier: String? = _uiState.value.filter.repairBarrier,
  ) {
    val updated = _uiState.value.filter.copy(
      scope = _uiState.value.scope,
      query = query,
      productCategory = productCategory?.takeIf { it.isNotBlank() },
      brand = brand?.takeIf { it.isNotBlank() },
      country = country?.takeIf { it.isNotBlank() },
      repairStatus = repairStatus?.takeIf { it.isNotBlank() },
      repairBarrier = repairBarrier?.takeIf { it.isNotBlank() },
    )
    _uiState.update { it.copy(filter = updated) }
  }

  fun runSearch() {
    val current = _uiState.value
    searchJob?.cancel()
    searchJob = viewModelScope.launch {
      val result = repository.search(current.filter.copy(scope = current.scope))
      _uiState.update { it.copy(searchResult = result) }
    }
  }

  fun clearFilters() {
    val scope = _uiState.value.scope
    _uiState.update { it.copy(prefilledOrderLabel = null) }
    loadScopeData(scope, OraSearchFilter(scope = scope))
  }

  fun prefillFromOrder(
    workshopCategory: String,
    brand: String,
    problem: String,
    isArabic: Boolean,
  ) {
    val key = "$workshopCategory|$brand|$problem"
    if (hasPrefilledKey == key || (workshopCategory.isBlank() && brand.isBlank() && problem.isBlank())) return
    hasPrefilledKey = key

    val mappedCat = repository.suggestOraEeeCategory(workshopCategory)
    val cleanBrand = brand.trim().takeIf { it.isNotBlank() }
    val cleanQuery = problem.trim().take(80)
    val label = listOfNotNull(mappedCat ?: workshopCategory.takeIf { it.isNotBlank() }, cleanBrand, cleanQuery.takeIf { it.isNotBlank() })
      .joinToString(" • ")

    val suggestedQuestion = if (isArabic) {
      "ما احتمالات نجاح الإصلاح وأبرز العوائق التاريخية لعطل: ${cleanQuery.ifBlank { mappedCat ?: "الجهاز" }} (${cleanBrand ?: "أي علامة"})؟"
    } else {
      "What do historical ORA outcomes and barriers show for ${cleanBrand ?: ""} ${mappedCat ?: workshopCategory}: ${cleanQuery.ifBlank { "repair attempt" }}?"
    }

    _uiState.update {
      it.copy(
        aiQuestion = suggestedQuestion.trim(),
        prefilledOrderLabel = label.takeIf { l -> l.isNotBlank() },
      )
    }

    val prefillFilter = OraSearchFilter(
      scope = OraScope.EEE,
      query = cleanQuery,
      productCategory = mappedCat,
      brand = cleanBrand,
    )
    loadScopeData(OraScope.EEE, prefillFilter)
  }

  fun updateAiQuestion(question: String) {
    _uiState.update { it.copy(aiQuestion = question) }
  }

  fun askAiAssistant(isArabic: Boolean) {
    val state = _uiState.value
    val q = state.aiQuestion.trim().ifBlank {
      if (isArabic) {
        "لخّص نتائج الإصلاح التاريخية وأبرز العوائق لهذا الفلتر."
      } else {
        "Summarize historical repair outcomes and barriers for the active filter."
      }
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isAiLoading = true) }
      val evidence = repository.buildAiEvidenceContext(
        productCategory = state.filter.productCategory,
        brand = state.filter.brand,
        symptomQuery = state.filter.query.ifBlank { q },
      )
      val result = aiRepository.analyzeWithEvidence(
        userQuestion = q,
        evidence = evidence,
        isArabic = isArabic,
      )
      _uiState.update { it.copy(isAiLoading = false, aiResult = result) }
    }
  }

  fun importLocalZip(uri: Uri, isArabic: Boolean) {
    if (_uiState.value.isImporting) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isImporting = true,
          importProgressEee = 0,
          importProgressNonEee = 0,
          statusMessage = null,
        )
      }
      val res = repository.importZipFromUri(uri) { eee, nonEee ->
        _uiState.update { it.copy(importProgressEee = eee, importProgressNonEee = nonEee) }
      }
      val status = repository.getLocalDbStatus()
      res.onSuccess { imported ->
        val msg = if (isArabic) {
          "تم استيراد ${imported.eeeInserted} سجل EEE و${imported.nonEeeInserted} سجل Non-EEE محليًا (تخطي مكرر: ${imported.eeeSkippedDuplicate + imported.nonEeeSkippedDuplicate})."
        } else {
          "Imported ${imported.eeeInserted} EEE & ${imported.nonEeeInserted} Non-EEE records locally (skipped duplicates: ${imported.eeeSkippedDuplicate + imported.nonEeeSkippedDuplicate})."
        }
        val refreshed = repository.search(_uiState.value.filter.copy(scope = _uiState.value.scope))
        _uiState.update {
          it.copy(
            isImporting = false,
            lastImportResult = imported,
            localDbStatus = status,
            searchResult = refreshed,
            statusMessage = msg,
          )
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isImporting = false,
            localDbStatus = status,
            statusMessage = err.localizedMessage ?: if (isArabic) "فشل استيراد ملف ZIP." else "Failed to import ZIP archive.",
          )
        }
      }
    }
  }

  fun rollbackLocalOraDb(isArabic: Boolean) {
    viewModelScope.launch {
      repository.rollbackClearLocalDb()
      val status = repository.getLocalDbStatus()
      val refreshed = repository.search(_uiState.value.filter.copy(scope = _uiState.value.scope))
      _uiState.update {
        it.copy(
          localDbStatus = status,
          lastImportResult = null,
          searchResult = refreshed,
          statusMessage = if (isArabic) {
            "تم مسح قاعدة بيانات ORA المحلية والعودة لطبقة الملخص الموثق دون المساس بقاعدة الورشة."
          } else {
            "Local ORA SQLite DB cleared (rolled back to verified asset summary without touching workshop DB)."
          },
        )
      }
    }
  }

  fun refreshStatus() {
    viewModelScope.launch {
      val status = repository.getLocalDbStatus()
      _uiState.update { it.copy(localDbStatus = status) }
    }
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }
}
