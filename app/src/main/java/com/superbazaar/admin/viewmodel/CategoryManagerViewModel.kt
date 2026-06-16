package com.superbazaar.admin.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.superbazaar.admin.data.CategoryConstants
import com.superbazaar.admin.utils.ImageUploader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

data class CategoryManagerState(
    val mainCategories: List<String> = CategoryConstants.MAIN_CATEGORIES,
    val subCategoryMatrix: Map<String, List<String>> = CategoryConstants.SUB_CATEGORY_MATRIX,
    val categoryImages: Map<String, String> = emptyMap(),
    val isLoading: Boolean = false,
    val uploadingCategory: String? = null,
    val error: String? = null
)

@HiltViewModel
class CategoryManagerViewModel @Inject constructor(
    private val firestore: FirebaseFirestore
) : ViewModel() {

    private val _state = MutableStateFlow(CategoryManagerState())
    val state: StateFlow<CategoryManagerState> = _state.asStateFlow()

    private val _uiEvent = MutableSharedFlow<String>()
    val uiEvent: SharedFlow<String> = _uiEvent.asSharedFlow()

    init {
        listenToCategories()
    }

    private fun listenToCategories() {
        _state.update { it.copy(isLoading = true) }
        firestore.collection("categories").addSnapshotListener { snapshot, error ->
            if (error != null) {
                _state.update { it.copy(isLoading = false, error = error.message) }
                return@addSnapshotListener
            }

            val imageMap = snapshot?.documents?.associate { doc ->
                (doc.getString("name") ?: "") to (doc.getString("imageUrl") ?: "")
            } ?: emptyMap()

            _state.update { it.copy(categoryImages = imageMap, isLoading = false) }
        }
    }

    fun uploadCategoryImage(category: String, imageUri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(uploadingCategory = category) }
            try {
                val imageUrl = ImageUploader.uploadImageToCloudinary(imageUri)
                if (imageUrl != null) {
                    firestore.collection("categories").document(category).set(
                        mapOf("name" to category, "imageUrl" to imageUrl)
                    ).await()
                    _uiEvent.emit("$category image updated successfully!")
                } else {
                    _uiEvent.emit("Failed to upload image.")
                }
            } catch (e: Exception) {
                _uiEvent.emit("Error: ${e.message}")
            } finally {
                _state.update { it.copy(uploadingCategory = null) }
            }
        }
    }
}
