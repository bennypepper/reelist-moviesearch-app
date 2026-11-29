package io.github.bennypepper.reelist.ui

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.activityViewModels
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import io.github.bennypepper.reelist.R
import io.github.bennypepper.reelist.databinding.DialogApiKeyBinding

class ApiKeyDialog : BottomSheetDialogFragment() {

    private var _binding: DialogApiKeyBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogApiKeyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val isLive = viewModel.getEffectiveApiKey().isNotBlank()
        binding.tvApiKeyStatus.text = getString(
            if (isLive) R.string.api_key_status_live else R.string.api_key_status_demo
        )

        val savedKey = viewModel.getSavedCustomApiKey()
        if (savedKey.isNotEmpty()) {
            binding.etApiKey.setText(savedKey)
            binding.etApiKey.setSelection(savedKey.length)
        }

        binding.etApiKey.doAfterTextChanged {
            binding.tvApiKeyError.isVisible = false
        }

        binding.etApiKey.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitKey()
                true
            } else {
                false
            }
        }

        binding.btnSaveApiKey.setOnClickListener {
            triggerSubtleHaptic(it)
            submitKey()
        }

        binding.btnUseDemoMode.setOnClickListener {
            triggerSubtleHaptic(it)
            viewModel.clearCustomApiKey()
            dismiss()
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return super.onCreateDialog(savedInstanceState).apply {
            setOnShowListener {
                applyGlassBlur(activity?.findViewById(R.id.blurContentRoot))
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.applyGlassBlur(activity?.findViewById(R.id.blurContentRoot))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun submitKey() {
        val enteredKey = binding.etApiKey.text?.toString()?.trim().orEmpty()
        if (enteredKey.isEmpty()) {
            binding.tvApiKeyError.isVisible = true
            return
        }
        viewModel.saveCustomApiKey(enteredKey)
        dismiss()
    }

    companion object {
        const val TAG = "ApiKeyDialog"

        fun newInstance(): ApiKeyDialog = ApiKeyDialog()
    }
}
