package com.example.diplom.ui.fridge

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.diplom.databinding.FragmentFridgeBinding

class FridgeFragment : Fragment() {
    
    private var _binding: FragmentFridgeBinding? = null
    private val binding get() = _binding!!
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFridgeBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        binding.tvPlaceholder.text = "Холодильник\n\nЗдесь будут отображаться твои продукты"
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
