package com.odrixon.yadoviet.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class Branch(
    val id: Long,
    val userId: Long,
    val name: String,
    val status: Int,
    val isActive: Boolean,
    val isPrimary: Boolean,
    val canOperate: Boolean,
    val roomCount: Int
) {
    /** Cùng quy tắc với web (stores/branchSelection.ts → canSelect). */
    val selectable: Boolean get() = canOperate || status == 0 || !isActive

    companion object {
        fun fromJson(o: JSONObject) = Branch(
            id = o.optLong("id"),
            userId = o.optLong("userId"),
            name = o.optString("name"),
            status = o.optInt("status"),
            isActive = o.optBoolean("isActive"),
            isPrimary = o.optBoolean("isPrimary"),
            canOperate = o.optBoolean("canOperate"),
            roomCount = o.optInt("roomCount")
        )
    }
}

sealed interface BranchLoadState {
    data object Idle : BranchLoadState
    data object Loading : BranchLoadState
    data object Loaded : BranchLoadState
    data class Failed(val message: String) : BranchLoadState
}

/**
 * Danh sách chi nhánh (GET /branches) + chi nhánh đang chọn.
 * Lựa chọn được lưu local và đồng bộ sang web qua localStorage `yadoviet:selected-branch`
 * (cùng định dạng {ownerId, branchId} mà web dùng) → các trang WebView dùng đúng chi nhánh.
 */
object BranchRepository {
    private const val PREFS = "yadoviet_branch"
    private const val KEY_OWNER = "owner_id"
    private const val KEY_BRANCH = "branch_id"

    private lateinit var appContext: Context

    private val _branches = MutableStateFlow<List<Branch>>(emptyList())
    val branches: StateFlow<List<Branch>> = _branches.asStateFlow()

    private val _selected = MutableStateFlow<Branch?>(null)
    val selected: StateFlow<Branch?> = _selected.asStateFlow()

    private val _loadState = MutableStateFlow<BranchLoadState>(BranchLoadState.Idle)
    val loadState: StateFlow<BranchLoadState> = _loadState.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    suspend fun load() {
        // Tải lại khi đã có dữ liệu (quay về trang chủ) → làm ngầm, không hiện trạng thái đang tải
        val silent = _loadState.value is BranchLoadState.Loaded
        if (!silent) _loadState.value = BranchLoadState.Loading
        try {
            val array = AuthRepository.authorized { bearer ->
                ApiClient.get("/branches", bearer).optJSONArray("data") ?: JSONArray()
            }
            val list = (0 until array.length()).map { Branch.fromJson(array.getJSONObject(it)) }
            _branches.value = list
            _selected.value = pickDefault(list)?.also { save(it) }
            _loadState.value = BranchLoadState.Loaded
        } catch (e: ApiException) {
            if (!silent) _loadState.value = BranchLoadState.Failed(e.message ?: "Không tải được danh sách chi nhánh")
        }
    }

    fun select(branch: Branch) {
        if (!branch.selectable) return
        _selected.value = branch
        save(branch)
    }

    fun clear() {
        _branches.value = emptyList()
        _selected.value = null
        _loadState.value = BranchLoadState.Idle
        prefs().edit().clear().apply()
    }

    /**
     * Script đồng bộ chi nhánh đang chọn sang web: ghi localStorage và (nếu trang đã có bridge)
     * cập nhật ngay store Pinia để trang đang mở đổi theo, không cần tải lại.
     */
    fun webSyncScript(): String? {
        val branch = _selected.value ?: return null
        return """
            (function(){
              try {
                localStorage.setItem('yadoviet:selected-branch', JSON.stringify({ownerId:${branch.userId},branchId:${branch.id}}));
                if (window.YadoVietSelectBranch) window.YadoVietSelectBranch(${branch.userId}, ${branch.id});
              } catch (e) {}
            })();
        """.trimIndent()
    }

    /** Giống web: chi nhánh đã lưu → chi nhánh chính → chi nhánh đầu tiên chọn được. */
    private fun pickDefault(list: List<Branch>): Branch? {
        val available = list.filter { it.selectable }
        val owner = list.firstOrNull()?.userId
        val prefs = prefs()
        val savedId = if (prefs.getLong(KEY_OWNER, -1) == owner) prefs.getLong(KEY_BRANCH, -1) else -1
        return available.firstOrNull { it.id == savedId }
            ?: available.firstOrNull { it.isPrimary }
            ?: available.firstOrNull()
    }

    private fun save(branch: Branch) {
        prefs().edit().putLong(KEY_OWNER, branch.userId).putLong(KEY_BRANCH, branch.id).apply()
    }

    private fun prefs() = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
