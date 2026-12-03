package com.easyfitness.programs

import android.annotation.SuppressLint
import android.content.Context
import android.database.Cursor
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.net.toUri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.View.GONE
import android.view.View.OnClickListener
import android.view.View.OnFocusChangeListener
import android.view.View.OnKeyListener
import android.view.View.OnLongClickListener
import android.view.View.VISIBLE
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.AdapterView.OnItemClickListener
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.Button
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.commit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.easyfitness.BtnClickListener
import com.easyfitness.DAO.Cardio
import com.easyfitness.DAO.DAOCardio
import com.easyfitness.DAO.DAOExerciseInProgram
import com.easyfitness.DAO.DAOFonte
import com.easyfitness.DAO.DAOMachine
//import com.easyfitness.DAO.DAOMachine.TYPE_CARDIO
//import com.easyfitness.DAO.DAOMachine.TYPE_STRENGTH
//import com.easyfitness.DAO.DAOMachine.TYPE_STATIC
import com.easyfitness.DAO.DAOProgram
import com.easyfitness.DAO.DAORecord
import com.easyfitness.DAO.DAOStatic
import com.easyfitness.DAO.ExerciseInProgram
import com.easyfitness.DAO.Fonte
import com.easyfitness.DAO.IRecord
import com.easyfitness.DAO.Machine
import com.easyfitness.DAO.Profile
import com.easyfitness.DAO.Program
import com.easyfitness.DAO.StaticExercise
import com.easyfitness.DAO.Weight
import com.easyfitness.R
import com.easyfitness.SettingsFragment
import com.easyfitness.TimePickerDialogFragment
import com.easyfitness.databinding.TabProgramRunnerBinding
import com.easyfitness.machines.ExerciseDetailsPager
import com.easyfitness.utils.DateConverter
import com.easyfitness.utils.ImageUtil
import com.easyfitness.utils.UnitConverter
import com.fitworkoutfast.MainActivity
import com.ikovac.timepickerwithseconds.view.MyTimePickerDialog
import com.onurkaganaldemir.ktoastlib.KToast
import com.pacific.timer.rx3.Rx3Timer
import io.github.ilyapavlovskii.multiplatform.youtubeplayer.SimpleYouTubePlayerOptionsBuilder
import io.github.ilyapavlovskii.multiplatform.youtubeplayer.YouTubePlayer
import io.github.ilyapavlovskii.multiplatform.youtubeplayer.YouTubePlayerHostState
import io.github.ilyapavlovskii.multiplatform.youtubeplayer.YouTubePlayerState
import io.github.ilyapavlovskii.multiplatform.youtubeplayer.YouTubeVideoId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import pl.senpl.fitnesswithdemonstration.pl.senpl.fitnesswithdemonstration.SimpleButton
import timber.log.Timber
import java.io.IOException
import java.lang.Integer.parseInt
import java.text.DecimalFormat
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.time.Duration.Companion.seconds
import androidx.core.content.edit
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import androidx.core.view.get
import androidx.core.view.isVisible
import androidx.transition.Visibility
import com.easyfitness.DAO.DAOMachine.Companion.TYPE_CARDIO
import com.easyfitness.DAO.DAOMachine.Companion.TYPE_STATIC
import com.easyfitness.DAO.DAOMachine.Companion.TYPE_STRENGTH
//import androidx.fragment.app.FragmentStatePagerAdapter
//import androidx.viewpager2.widget.ViewPager2
import com.easyfitness.utils.removePlaylistFromYoutubeUrl
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.FileNotFoundException

class ProgramRunner : Fragment(R.layout.tab_program_runner) {
    private val progressScaleFix: Int = 3
    private lateinit var mainActivity: MainActivity
    private var lTableColor = 1
    private var selectedType = TYPE_STRENGTH
    private lateinit var daoProgram: DAOProgram
    private var programId: Long = 1
    private var currentExerciseOrder = 0  //start from 0
    private var exercisesFromProgram: List<ExerciseInProgram> = emptyList()
    private val viewModel: ProgramViewModel by activityViewModels()
    private lateinit var daoRecord: DAORecord
    private lateinit var strengthRecordsDao: DAOFonte
    private lateinit var daoCardio: DAOCardio
    private lateinit var daoStatic: DAOStatic
    private lateinit var daoExerciseInProgram: DAOExerciseInProgram
    private lateinit var mDbMachine: DAOMachine
    private lateinit var swipeDetectorListener: SwipeDetectorListener
    private var restTimer: Rx3Timer? = null
    private lateinit var staticTimer: Rx3Timer
    private var staticTimerRunning: Boolean = false
    private var restTimerRunning: Boolean = false
    private val showVideoDialog = mutableStateOf(false)
    private lateinit var _binding: TabProgramRunnerBinding

    // This property is only valid between onCreateView and onDestroyView.
    private val binding get() = _binding

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = TabProgramRunnerBinding.inflate(inflater, container, false)
        return binding.root
    }


    private fun clearExerciseUI() {
        Timber.tag("ProgramRunner").d("Clearing all exercise UI components.")
        binding.exerciseIndicator.visibility = GONE
        binding.currentExerciseNumber.text = "0"
        binding.exerciseInProgramNumber.text = "0"
//        clearExerciseDetails()
    }
//    private val ARG_OBJECT = "object"

//    class DemoCollectionPagerAdapter(fm: FragmentManager) : FragmentStatePagerAdapter(fm) {
//
//        override fun getCount(): Int  = 100
//
//        override fun getItem(i: Int): Fragment {
//            val fragment = DemoObjectFragment()
//            fragment.arguments = Bundle().apply {
//                // Our object is just an integer :-P
//                putInt("demoObj", i + 1)
//            }
//            return fragment
//        }
//
//        override fun getPageTitle(position: Int): CharSequence {
//            return "OBJECT ${(position + 1)}"
//        }
//    }

    class DemoObjectFragment : Fragment() {

        override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
        ): View {
            return inflater.inflate(R.layout.program_pager, container, false)
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            arguments?.takeIf { it.containsKey("demoObj") }?.apply {
                val textView: TextView = view.findViewById(android.R.id.text1)
                textView.text = getInt("demoObj").toString()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Initialization of the database
        daoProgram = DAOProgram(requireContext())

        daoRecord = DAORecord(requireContext())
        strengthRecordsDao = DAOFonte(requireContext())
        daoCardio = DAOCardio(requireContext())
        daoStatic = DAOStatic(requireContext())
        mDbMachine = DAOMachine(requireContext())
        val sharedPreferences =
            activity?.getPreferences(Context.MODE_PRIVATE)//PreferenceManager.getDefaultSharedPreferences(activity)
        daoExerciseInProgram = DAOExerciseInProgram(requireContext())

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.exercises.collect { exercises ->
                        exercisesFromProgram = exercises
                        if (exercises.isNotEmpty()) {
                            binding.exerciseIndicator.initDots(exercises.size)
                            if (currentExerciseOrder < exercises.size) {
                                try {
                                    binding.exerciseIndicator.setDotSelection(currentExerciseOrder)
                                } catch (_: Exception) {
                                    binding.exerciseIndicator.invalidate()
                                    binding.exerciseIndicator.visibility = GONE
                                    Timber.w("IllegalState when changing to bigger exercise")
                                }
                            }
                            binding.exerciseInProgramNumber.text = exercises.size.toString()
                            binding.exerciseIndicator.visibility = VISIBLE
                            refreshData() // ADDED: Refresh data when program is loaded
                        } else {
                            binding.exerciseIndicator.visibility = GONE
                            clearExerciseUI()
                            if (viewModel.programs.value.isNotEmpty()) {
                                val profileId: Long =
                                    (requireActivity() as MainActivity).currentProfile.id
                                val programsFragment = ProgramsFragment.newInstance("", profileId)
                                requireActivity().supportFragmentManager.commit {
                                    addToBackStack(null)
                                    add(R.id.fragment_container, programsFragment)
                                }
                            }
                        }
                    }
                }
                launch {
                    viewModel.currentExerciseOrder.collect { order ->
                        currentExerciseOrder = order
                        binding.currentExerciseNumber.text = (order + 1).toString()
                        if (exercisesFromProgram.isNotEmpty() && order < exercisesFromProgram.size) {
                            try { //required cos setDotIndicator crash when go from bigger number to smaller
                                binding.exerciseIndicator.setDotSelection(currentExerciseOrder)
                            } catch (_: Exception) {
                                binding.exerciseIndicator.invalidate()
                                binding.exerciseIndicator.visibility = GONE
                                Timber.w("IllegalState when changing to bigger exercise")
                            }
                        }
                        refreshData()
                    }
                }
                launch {
                    viewModel.selectedProgramId.collect { id ->
                        if (id != -1L) {
                            programId = id
                            saveToPreference("currentProgram", id)
                        }
                    }
                }
            }
        }

        swipeDetectorListener = SwipeDetectorListener(this)
        mDbMachine = DAOMachine(requireContext())
        selectedType = TYPE_STRENGTH
        binding.imageExerciseThumb.setOnClickListener {
            val m = mDbMachine.getMachine(binding.exerciseEdit.text.toString())
            if (m != null) {
                val profileId: Long = (requireActivity() as MainActivity).currentProfile.id
                val machineDetailsFragment = ExerciseDetailsPager.newInstance(m.id, profileId)
                requireActivity().supportFragmentManager.commit {
                    addToBackStack(null)
                    add(R.id.fragment_container, machineDetailsFragment)
                }
            }
        }
        binding.nextExerciseArrow.setOnClickListener(clickArrows)
        binding.previousExerciseArrow.setOnClickListener(clickArrows)
        binding.addButton.setOnClickListener(clickAddButton)
        binding.failButton.setOnClickListener(clickFailButton)
        binding.durationEdit.setOnClickListener(clickDateEdit)
        binding.exerciseEdit.setOnKeyListener(checkExerciseExists)
        binding.exerciseEdit.onItemClickListener = onItemClickFilterList

        binding.restTimeEdit.onFocusChangeListener = restTimeEditChange
        restoreSharedParams()
        var weightUnit = UnitConverter.UNIT_KG
        try {
            weightUnit =
                sharedPreferences?.getString(SettingsFragment.WEIGHT_UNIT_PARAM, "0")?.toInt()!!
        } catch (_: NumberFormatException) {
            Timber.d("Not important")
        }
        binding.unitShow.text = getString(R.string.kg)
        if (weightUnit == UnitConverter.UNIT_LBS)
            binding.unitShow.text = getString(R.string.Lbs)
        val distanceUnit: Int = try {
            sharedPreferences?.getString(SettingsFragment.DISTANCE_UNIT_PARAM, "0")?.toInt()!!
        } catch (_: Exception) {
            UnitConverter.UNIT_KM
        }
        binding.unitDistanceSpinner.setSelection(distanceUnit)

        val poidsEditChange = OnFocusChangeListener { _: View?, hasFocus: Boolean ->
            if (!hasFocus) {
                binding.saveWeight.visibility = VISIBLE
            }
        }
        binding.poidsEdit.onFocusChangeListener = poidsEditChange
        binding.saveWeight.setOnClickListener {
            try {
                val weightToUpdate = binding.poidsEdit.text.toString()
                val weightTStore = weightToUpdate.toFloat()
                if (exercisesFromProgram.isNotEmpty()) {
                    daoExerciseInProgram.updateString(
                        exercisesFromProgram[currentExerciseOrder],
                        DAOExerciseInProgram.WEIGHT,
                        weightTStore.toString()
                    )
                    Toast.makeText(
                        context,
                        getString(R.string.saved_into_program) + " " + weightTStore,
                        Toast.LENGTH_SHORT
                    ).show()
                    binding.saveWeight.visibility = GONE
                }
            } catch (_: NumberFormatException) {
                Timber.d("Not saved")
            }
        }

        binding.notesInExercise.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                if (exercisesFromProgram.isNotEmpty()) {
                    updateNote()
                }
            }

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        val repsEditChange = OnFocusChangeListener { _: View?, hasFocus: Boolean ->
//            if (!hasFocus) {
            binding.saveReps.visibility = VISIBLE
//            }
        }
        binding.repsPicker.onFocusChangeListener = repsEditChange
        binding.saveReps.setOnClickListener {
            try {
                val repsToUpdate = binding.repsPicker.progress.toString()
                if (exercisesFromProgram.isNotEmpty()) {
                    daoExerciseInProgram.updateString(
                        exercisesFromProgram[currentExerciseOrder],
                        DAOExerciseInProgram.REPETITION,
                        repsToUpdate
                    )
                    Toast.makeText(
                        context,
                        getString(R.string.saved_into_program) + " " + repsToUpdate,
                        Toast.LENGTH_SHORT
                    ).show()
                    binding.saveReps.visibility = GONE
                }
            } catch (_: NumberFormatException) {
                Timber.d("Not saved")
            }
        }

        binding.exerciseIndicator.onSelectListener = {
            viewModel.setCurrentExerciseOrder(it)
        }

        binding.stopWorkoutButton.setOnClickListener {
            viewModel.stopWorkout()
        }

        binding.showExerciseButton.setOnClickListener {
            showVideoDialog.value = true
        }


        if (requireContext().getSharedPreferences("swipeGesturesSwitch", Context.MODE_PRIVATE)
                .getBoolean("swipeGesturesSwitch", true)
        ) {
            binding.recordList.setOnTouchListener(swipeDetectorListener) //this is different view so require separate listener to work
            binding.tabProgramRunner.setOnTouchListener(swipeDetectorListener)
        }

        binding.composeView.setContent {
            if (showVideoDialog.value) {
                ShowVideoDialog()
            }
        }
    }

    @Composable
    private fun PlayTube(videoUrl: String) {
        if (videoUrl.isNotEmpty()) {
            if (videoUrl.contains("youtu")) {
                var videoHash = videoUrl
                if (videoUrl.contains("?v=")) {
                    videoHash = videoUrl.substring(videoUrl.indexOf("?v=") + "?v=".length)
                }
                if (videoUrl.contains("https://youtu.be/")) {
                    videoHash = videoUrl.substring(
                        videoUrl.indexOf("youtu.be") + "youtu.be".length + 1,
                        videoUrl.indexOf("?")
                    )
                }
                if (videoUrl.contains("https://youtube.com/")) {
                    videoHash = videoUrl.substring(
                        videoUrl.indexOf("youtube.be") + "youtube.be".length + 1,
                        videoUrl.indexOf("?")
                    )
                }
                if (videoHash.contains("&")) {
                    videoHash = videoHash.substring(0, videoHash.indexOf("&"))
                }
                var startTime = 0
                if (videoUrl.contains("t=")) {
                    var timeString = videoUrl.substring(videoUrl.lastIndexOf("t=") + "t=".length)
                    if (timeString.contains('s')) {
                        timeString = timeString.substring(0, timeString.lastIndexOf('s'))
                    }
                    try {
                        val re = Regex("[^0-9 ]")
                        val onlySeconds = re.replace(timeString, "")
                        startTime = parseInt(onlySeconds)
                    } catch (_: NumberFormatException) {
                        KToast.infoToast(
                            requireActivity(),
                            "Failed to convert string to number:$timeString",
                            Gravity.BOTTOM,
                            KToast.LENGTH_LONG
                        )
                    }
                }
                KToast.infoToast(
                    requireActivity(),
                    "videoHash: $videoHash ", Gravity.BOTTOM, KToast.LENGTH_SHORT
                )
                val hasRunOnceActionForThisVideo = remember { mutableStateOf(false) }

                PlayVideo(videoHash, startTime, hasRunOnceActionForThisVideo)
            }
        }
    }

    @SuppressLint("CoroutineCreationDuringComposition")
    @Composable
    private fun PlayVideo(
        youtubeUrl: String,
        startTime: Int,
        hasRunOnceActionForThisVideo: MutableState<Boolean>
    ) {
        val coroutineScope = rememberCoroutineScope()
        val hostState = remember { YouTubePlayerHostState() }
        when (val state = hostState.currentState) {
            is YouTubePlayerState.Error -> {
                //TODO show error but only once so to not throw that many errors into user face
//                Text(text = "Error: ${state.message}")
//                    KToast.infoToast(
//                    requireActivity(),
//                    "State error:${state.message}",
//                    Gravity.BOTTOM,
//                    KToast.LENGTH_SHORT
//                    )
            }

            YouTubePlayerState.Idle -> {
                // Do nothing, waiting for initialization
            }

            is YouTubePlayerState.Playing -> {
            }

            YouTubePlayerState.Ready -> {
                LaunchedEffect(youtubeUrl, startTime, coroutineScope) {
                    try {
                        Timber.d("Coroutine: Starting video load for ID: $youtubeUrl")
                        hostState.loadVideo(YouTubeVideoId(youtubeUrl))
                        Timber.d("Coroutine: loadVideo completed for ID: ${YouTubeVideoId(youtubeUrl)}")
                        hostState.play()
                        if (startTime > 0) {
                            Timber.d("Coroutine: Seeking to $startTime")
                            hostState.seekTo(startTime.seconds)
                            Timber.d("Coroutine: seekTo completed.")
                        }

                        // 3. Optional: Call play after loading and seeking
                        // Timber.d("Coroutine: Attempting to play video.")
                        // hostState.play() // Also a suspend function
                        // Timber.d("Coroutine: Play command sent.")
                    } catch (e: Exception) {
                        Timber.e(e, "Error in YouTube player coroutine (loading/seeking)")
                        // Handle exceptions appropriately, e.g., show an error message
                    }
                }
            }
        }

        ShowVideo(hostState, coroutineScope, startTime)
    }

    @Composable
    private fun ShowVideo(
        hostState: YouTubePlayerHostState,
        coroutineScope: CoroutineScope,
        startSeconds: Int
    ) {
        YouTubePlayer(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            hostState = hostState,
            options = SimpleYouTubePlayerOptionsBuilder.builder {
                autoplay(false)
                controls(false)
                rel(false)
                ivLoadPolicy(false)
                ccLoadPolicy(false)
                fullscreen = true
            },
        )
        Column(
            verticalArrangement = Arrangement.Bottom,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                SimpleButton(text = "Show exercise") {
                    coroutineScope.launch { hostState.seekTo(startSeconds.seconds) }
                }
                SimpleButton(text = "Pause") {
                    coroutineScope.launch { hostState.pause() }
                }
                SimpleButton(text = "Play") {
                    coroutineScope.launch { hostState.play() }
                }
                SimpleButton(text = "Mute") {
                    coroutineScope.launch { hostState.mute() }
                }
                SimpleButton(text = "Unmute") {
                    coroutineScope.launch { hostState.unMute() }
                }
            }
        }
    }

//    private fun seekToTimeVideoPlaying(
//        hostState: YouTubePlayerHostState,
//        coroutineScope: CoroutineScope,
//        secondsOfStart: Int
//    ) {
//        coroutineScope.launch { hostState.seekTo(secondsOfStart.seconds) }
//    }

    @SuppressLint("SetTextI18n")
    private fun changeExercise(selected: Int) {
        currentExerciseOrder = selected
        binding.currentExerciseNumber.text = (selected + 1).toString()
        refreshData()
    }

    @SuppressLint("SetTextI18n")
    fun nextExercise() {
        viewModel.nextExercise()
    }


    @SuppressLint("SetTextI18n")
    fun previousExercise() {
        viewModel.previousExercise()
    }

    fun saveToPreference(prefName: String?, prefLongToSet: Long?) {
        val sharedPref = requireContext().getSharedPreferences(prefName, Context.MODE_PRIVATE)
        sharedPref.edit {
            putLong(prefName, prefLongToSet!!)
        }
    }

    fun saveToPreference(prefName: String?, prefIntToSet: Int?) {
        val sharedPref = requireContext().getSharedPreferences(prefName, Context.MODE_PRIVATE)
        sharedPref.edit {
            putInt(prefName, prefIntToSet!!)
        }
    }

    private val durationSet =
        MyTimePickerDialog.OnTimeSetListener { _, hourOfDay: Int, minute: Int, second: Int ->
            val strMinute: String = if (minute < 10) "0$minute" else minute.toString()
            val strHour: String = if (hourOfDay < 10) "0$hourOfDay" else hourOfDay.toString()
            val strSecond: String = if (second < 10) "0$second" else second.toString()
            val date = "$strHour:$strMinute:$strSecond"
            binding.durationEdit.text = date
            hideKeyboard()
        }

    private val clickArrows = OnClickListener { v: View ->
        when (v.id) {
            R.id.nextExerciseArrow -> nextExercise()
            R.id.previousExerciseArrow -> previousExercise()
        }
    }
    private val checkExerciseExists = OnKeyListener { _: View?, _: Int, _: KeyEvent? ->
        val lMach = mDbMachine.getMachine(binding.exerciseEdit.text.toString())
        if (lMach != null) {
            changeExerciseTypeUI(lMach.type)
        }
        false
    }
    private val restTimeEditChange = OnFocusChangeListener { _: View?, hasFocus: Boolean ->
        if (!hasFocus) {
            saveSharedParams()
        }
    }
    private val itemClickDeleteRecord =
        BtnClickListener { idToDelete: Long -> showDeleteDialog(idToDelete) }
    private val itemClickCopyRecord = BtnClickListener { id: Long ->
        val r: IRecord? = daoRecord.getRecord(id)
        if (r != null) {
            setCurrentMachine(r.exercise!!, r.type)
            when (r.type) {
                TYPE_STRENGTH -> {
                    val f = r as Fonte
                    binding.repsPicker.progress = f.repetition
                    binding.seriesEdit.setText(String.format(Locale.ENGLISH, "%d", f.serie))
                    val numberFormat = DecimalFormat("#.##")
                    var poids = f.poids
                    if (f.unit == UnitConverter.UNIT_LBS) {
                        poids = UnitConverter.KgtoLbs(poids)
                    }
                    binding.unitShow.text = String.format(Locale.ENGLISH, "%d", f.unit.toString())
                    binding.poidsEdit.setText(numberFormat.format(poids))
                }

                TYPE_STATIC -> {
                    val f = r as StaticExercise
                    binding.secondsEdit.setText(String.format(Locale.ENGLISH, "%d", f.second))
                    binding.seriesEdit.setText(String.format(Locale.ENGLISH, "%d", f.serie))
                    val numberFormat = DecimalFormat("#.##")
                    binding.poidsEdit.setText(numberFormat.format(f.poids.toDouble()))
                }

                TYPE_CARDIO -> {
                    val c = r as Cardio
                    val numberFormat = DecimalFormat("#.##")
                    var distance = c.distance
                    if (c.distanceUnit == UnitConverter.UNIT_MILES) {
                        distance = UnitConverter.KmToMiles(c.distance)
                    }
                    binding.unitDistanceSpinner.setSelection(c.distanceUnit)
                    binding.distanceEdit.setText(numberFormat.format(distance.toDouble()))
                    binding.durationEdit.text =
                        DateConverter.durationToHoursMinutesSecondsStr(c.duration)
                }
            }
            KToast.infoToast(
                mainActivity,
                getString(R.string.recordcopied),
                Gravity.BOTTOM,
                KToast.LENGTH_SHORT
            )
        }
    }

    private val restClickTimer = OnClickListener {
        restTimer?.restart()
    }


    private val clickStaticTimer = OnClickListener {
        if (!::staticTimer.isInitialized) return@OnClickListener
        staticTimerRunning = if (!staticTimerRunning) {
            if (staticTimer.isPause) {
                staticTimer.resume()
            } else {
                staticTimer.start()
            }
            true
        } else {
            staticTimer.pause()
            false
        }
    }

    private val clickStaticReset = OnClickListener {
        if (!::staticTimer.isInitialized) return@OnClickListener
        staticTimer.restart()
        staticTimerRunning = true
    }

    private val clickResetStaticTimer = OnLongClickListener {
        if (!::staticTimer.isInitialized) return@OnLongClickListener true
        staticTimer.restart()
        staticTimerRunning = true
        true
    }

    @Composable
    fun ShowVideoDialog() {
        if (showVideoDialog.value) {
            Dialog(onDismissRequest = { showVideoDialog.value = false }
            ) {
                if (exercisesFromProgram.isNotEmpty()) {
                    val youtubeUrl = removePlaylistFromYoutubeUrl(
                        this,
                        exercisesFromProgram[currentExerciseOrder].urlVideoStart
                    )
                    PlayTube(youtubeUrl.videoHash)
//                }else{
//                    KToast.normalToast(activity,"No Exercises, add them",Gravity.BOTTOM,KToast.LENGTH_SHORT)
                }
            }
        }
    }

    @SuppressLint("SetTextI18n", "UseKtx")
    private val clickAddButton = OnClickListener {
        if (exercisesFromProgram.isEmpty()) {
            KToast.warningToast(
                requireActivity(),
                resources.getText(R.string.emptyExercisesInProgram).toString(),
                Gravity.BOTTOM,
                KToast.LENGTH_LONG
            )
            return@OnClickListener
        }
        if (binding.exerciseEdit.text.toString().isEmpty()) {
            KToast.warningToast(
                requireActivity(),
                resources.getText(R.string.missinginfo).toString(),
                Gravity.BOTTOM,
                KToast.LENGTH_SHORT
            )
            return@OnClickListener
        }
        val exerciseType: Int
        val lMachine = mDbMachine.getMachine(binding.exerciseEdit.text.toString())
        exerciseType = lMachine?.type ?: selectedType
        var restTime = 60
        try {
            restTime = binding.restTimeEdit.text.toString().toInt()
        } catch (_: NumberFormatException) {
            binding.restTimeEdit.setText("60")
        }
        val date = Date()
        val timeStr = DateConverter.currentTime()
//        binding.exerciseIndicator[currentExerciseOrder].setBackgroundColor("#CD5B55".toColorInt())
        if (currentExerciseOrder < binding.exerciseIndicator.childCount) {
            binding.exerciseIndicator[currentExerciseOrder].background =
                "#CD5B55".toColorInt().toDrawable()
        }
        when (exerciseType) {
            TYPE_STRENGTH -> {
                if (binding.seriesEdit.text.toString().isEmpty() ||
                    binding.poidsEdit.text.toString().isEmpty()
                ) {
                    KToast.warningToast(
                        requireActivity(),
                        resources.getText(R.string.missinginfo).toString(),
                        Gravity.BOTTOM,
                        KToast.LENGTH_SHORT
                    )
                    return@OnClickListener
                }
                val tmpPoids = binding.poidsEdit.text.toString().replace(",".toRegex(), ".")
                    .toFloat()  /* Weight conversion */
                val unitPoids = UnitConverter.UNIT_KG // Kg
                strengthRecordsDao.addBodyBuildingRecord(
                    date,
                    binding.exerciseEdit.text.toString(),
                    binding.seriesEdit.text.toString().toInt(),
                    binding.repsPicker.progress,
                    tmpPoids, // Always save in KG
                    getProfilFromMain(),
                    unitPoids, // Store Unit for future display
                    binding.notesInExercise.text.toString(), //Notes
                    timeStr
                )
            }

            TYPE_STATIC -> {
                if (binding.seriesEdit.text.toString().isEmpty() ||
                    binding.secondsEdit.text.toString().isEmpty()
                ) {
                    KToast.warningToast(
                        requireActivity(),
                        resources.getText(R.string.missinginfo).toString(),
                        Gravity.BOTTOM,
                        KToast.LENGTH_SHORT
                    )
                    return@OnClickListener
                }
                if (binding.poidsEdit.text.toString().isEmpty()) {
                    binding.poidsEdit.setText("0,0")
                }
                /* Weight conversion */
                val tmpPoids =
                    binding.poidsEdit.text.toString().replace(",".toRegex(), ".").toFloat()
                val unitPoids = UnitConverter.UNIT_KG // Kg
                try {
                    restTime = binding.restTimeEdit.text.toString().toInt()
                } catch (_: NumberFormatException) {
                    restTime = 0
                    binding.restTimeEdit.setText("0")
                }
                daoStatic.addStaticRecord(
                    date,
                    binding.exerciseEdit.text.toString(),
                    binding.seriesEdit.text.toString().toInt(),
                    binding.secondsEdit.text.toString().toInt(),
                    tmpPoids,
                    getProfilFromMain(),
                    unitPoids, // Store Unit for future display
                    binding.notesInExercise.text.toString(), //Notes
                    timeStr
                )
                if (binding.poidsEdit.equals("0,0")) {
                    binding.poidsEdit.setText("")
                }
            }

            TYPE_CARDIO -> {
                if (binding.durationEdit.text.toString().isEmpty() &&  // Only one is mandatory
                    binding.distanceEdit.text.toString().isEmpty()
                ) {
                    KToast.warningToast(
                        requireActivity(),
                        resources.getText(R.string.missinginfo).toString() + " Distance missing",
                        Gravity.BOTTOM, KToast.LENGTH_SHORT
                    )
                    return@OnClickListener
                }
                var duration: Long
                try {
                    @SuppressLint("SimpleDateFormat") val dateFormat = SimpleDateFormat("HH:mm:ss")
                    dateFormat.timeZone = TimeZone.getTimeZone("GMT")
                    val tmpDate = dateFormat.parse(binding.durationEdit.text.toString())
                    duration = tmpDate!!.time
                } catch (e: ParseException) {
                    e.printStackTrace()
                    duration = 0
                }
                var distance: Float = if (binding.distanceEdit.text.toString().isEmpty()) {
                    0f
                } else {
                    binding.distanceEdit.text.toString().replace(",".toRegex(), ".").toFloat()
                }
                var unitDistance = UnitConverter.UNIT_KM
                if (binding.unitDistanceSpinner.selectedItem.toString()
                    == context?.getString(R.string.MilesUnitLabel)
                ) {
                    distance = UnitConverter.MilesToKm(distance) // Always convert to km
                    unitDistance = UnitConverter.UNIT_MILES
                }
                daoCardio.addCardioRecord(
                    date,
                    timeStr,
                    binding.exerciseEdit.text.toString(),
                    distance,
                    duration,
                    getProfilFromMain(),
                    unitDistance
                )
            }
        }
        requireActivity().findViewById<View>(R.id.drawer_layout)?.requestFocus()
        hideKeyboard()
        lTableColor = (lTableColor + 1) % 2 // Change the color each time you add data
        refreshData()
        val adapter = ArrayAdapter(
            requireView().context,
            android.R.layout.simple_dropdown_item_1line, daoRecord.getAllMachines(profile)
        )
        binding.exerciseEdit.setAdapter(adapter)
        // Launch Rest Countdown
        if (restTime != 0) {
            binding.restFillBackgroundProgress.visibility = VISIBLE
        }
        if (currentExerciseOrder < binding.exerciseIndicator.childCount) {
            binding.exerciseIndicator[currentExerciseOrder].setBackgroundColor("#6bd505".toColorInt())
        }
        runRest(restTime)
    }

    private val clickFailButton = OnClickListener {
        if (exercisesFromProgram.isNotEmpty() && currentExerciseOrder < binding.exerciseIndicator.childCount) {
//            binding.exerciseIndicator.background = "#CD5B55".toColorInt().toDrawable()
            binding.exerciseIndicator[currentExerciseOrder].setBackgroundColor("#CD5B55".toColorInt())
        }
    }

    private fun runRest(restTime: Int) {
        if (requireContext().getSharedPreferences("nextExerciseSwitch", Context.MODE_PRIVATE)
                .getBoolean("nextExerciseSwitch", true)
        ) {
            nextExercise()
        }
        if (restTime != 0) {
            binding.restFillBackgroundProgress.visibility = VISIBLE
            restTimerRunning = true
            binding.restFillBackgroundProgress.setDuration(restTime.toLong() * progressScaleFix)
            restTimer?.stop()
            restTimer = Rx3Timer.builder()
                .initialDelay(0)
                .take(restTime)
                .onEmit { count ->
                    if (!isAdded || context == null) return@onEmit
                    try {
                        binding.restFillBackgroundProgress.setProgress(count.toInt() * progressScaleFix)
                        if (count < 60) {
                            binding.countDown.text = getString(R.string.rest_counter, count)
                        } else {
                            val minutes: Int = ((count % 3600) / 60).toInt()
                            val seconds: Int = (count % 60).toInt()
                            binding.countDown.text =
                                getString(R.string.rest_counter_minutes, minutes, seconds)
                        }
                    } catch (_: Exception) {}
                }
                .onError {
                    if (isAdded && context != null) {
                        try {
                            binding.countDown.text = getString(R.string.error)
                        } catch (_: Exception) {}
                    }
                }
                .onComplete {
                    if (!isAdded || context == null) return@onComplete
                    try {
                        binding.countDown.text = getString(R.string.rest_finished)
                        binding.restFillBackgroundProgress.visibility = GONE
                        restTimerRunning = false
                        playSoundWithPriority("playRestSound", "restSound")
                    } catch (_: Exception) {}
                }
                .build()
            restTimer?.start()
            binding.restFillBackgroundProgress.setOnClickListener(restClickTimer)
        }
    }

    private val onItemClickFilterList =
        OnItemClickListener { _: AdapterView<*>?, _: View?, _: Int, _: Long ->
            setCurrentExercise(binding.exerciseEdit.text.toString())
        }

    //Required for cardio/duration
    private val clickDateEdit = OnClickListener { v: View ->
        when (v.id) {
            R.id.durationEdit -> showTimePicker(binding.durationEdit)
            R.id.exerciseEdit -> {
//                machineImage.setImageResource(R.drawable.ic_gym_bench_50dp)
                binding.minMaxLayout.visibility = GONE
            }
        }
    }

    private fun updateNote() {
        val previousNote = exercisesFromProgram[currentExerciseOrder].note
        if (binding.notesInExercise.text.toString() != previousNote) {
            daoExerciseInProgram.updateString(
                exercisesFromProgram[currentExerciseOrder],
                DAOExerciseInProgram.NOTES, binding.notesInExercise.text.toString()
            )
            exercisesFromProgram[currentExerciseOrder].note =
                binding.notesInExercise.text.toString()
        }
    }

    private fun showDeleteDialog(idToDelete: Long) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(resources.getString(R.string.DeleteRecordDialog))
            .setMessage(resources.getString(R.string.areyousure))
            .setNeutralButton(resources.getString(R.string.global_cancel)) { _, _ ->
            }
            .setNegativeButton(resources.getString(R.string.global_no)) { _, _ ->
            }
            .setPositiveButton(resources.getString(R.string.global_yes)) { _, _ ->
                daoRecord.deleteRecord(idToDelete)
                updateRecordTable(binding.exerciseEdit.text.toString())
                KToast.infoToast(
                    requireActivity(),
                    resources.getText(R.string.removedid).toString(),
                    Gravity.BOTTOM,
                    KToast.LENGTH_LONG
                )
            }
            .show()
    }

    override fun onStart() {
        super.onStart()
        mainActivity = requireActivity() as MainActivity
        requireActivity().window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onStop() {
        super.onStop()
        requireActivity().window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onDestroyView() {
        try {
            restTimer?.stop()
            restTimer = null
            if (::staticTimer.isInitialized) {
                staticTimer.stop()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        super.onDestroyView()
    }

    val name: String?
        get() {
            return requireArguments().getString("name")
        }

    @SuppressLint("CommitTransaction")
    private fun showTimePicker(timeTextView: TextView?) {
        val tx = timeTextView?.text.toString()
        val hour: Int = try {
            tx.substring(0, 2).toInt()
        } catch (_: Exception) {
            0
        }
        val min: Int = try {
            tx.substring(3, 5).toInt()
        } catch (_: Exception) {
            0
        }
        val sec: Int = try {
            tx.substring(6).toInt()
        } catch (_: Exception) {
            0
        }
        if (timeTextView!!.id == R.id.durationEdit) {
            val mDurationFrag = TimePickerDialogFragment.newInstance(durationSet, hour, min, sec)
            val fm = requireActivity().supportFragmentManager
            mDurationFrag.show(fm.beginTransaction(), "dialog_time")
        }
    }

    val fragment: ProgramRunner
        get() = this

    private val profile: Profile
        get() = mainActivity.currentProfile

    val machine: String
        get() = binding.exerciseEdit.text.toString()

    private fun setCurrentExercise(machineStr: String) {
        if (machineStr.isEmpty()) {
            binding.imageExerciseThumb.setImageResource(R.drawable.ic_gym_bench_50dp) // Default image
            binding.minMaxLayout.visibility = GONE
            return
        }
        val lMachine = mDbMachine.getMachine(machineStr)
        if (lMachine == null) {
            binding.exerciseEdit.setText("")
            binding.imageExerciseThumb.setImageResource(R.drawable.ic_gym_bench_50dp) // Default image
            changeExerciseTypeUI(TYPE_STRENGTH)
            return
        }
        // Update EditView
        binding.exerciseEdit.setText(lMachine.name)
        // Update exercise Image
        binding.imageExerciseThumb.setImageResource(R.drawable.ic_gym_bench_50dp) // Default image
        val imgUtil = ImageUtil()
        ImageUtil.setThumb(
            binding.imageExerciseThumb,
            imgUtil.getThumbPath(lMachine.picture)
        ) // Overwrite image is there is one
        // Update Table
        updateRecordTable(lMachine.name)
        // Update display type
        changeExerciseTypeUI(lMachine.type)
        // Update last values
        updateLastRecord(lMachine)
    }

    @SuppressLint("SetTextI18n")
    private fun setRunningExercise(exercise: ExerciseInProgram) {
        // Update EditView
        binding.exerciseEdit.setText(exercise.exerciseName)
        // Update exercise Image
        when (exercise.type) {
            TYPE_CARDIO -> {
                binding.imageExerciseThumb.setImageResource(R.drawable.ic_training_white_50dp)
            }

            TYPE_STATIC -> {
                binding.imageExerciseThumb.setImageResource(R.drawable.ic_static)
                val staticPrepareTime = 5
                binding.staticFillBackgroundProgress.setDuration(((exercise.seconds + staticPrepareTime) * progressScaleFix).toLong())
                staticTimer = Rx3Timer.builder()
                    .initialDelay(0)
                    .take(exercise.seconds + staticPrepareTime)
                    .onEmit { count ->
                        if (!isAdded || context == null) return@onEmit
                        try {
                            binding.staticFillBackgroundProgress.setProgress(count.toInt() * progressScaleFix)
                            if (count < 60) {
                                binding.countDownStatic.text = getString(R.string.count_string, count)
                            } else {
                                val minutes: Int = ((count % 3600) / 60).toInt()
                                val seconds: Int = (count % 60).toInt()
                                binding.countDownStatic.text =
                                    getString(R.string.static_counter_minutes, minutes, seconds)
                            }
                        } catch (_: Exception) {}
                    }
                    .onError {
                        if (isAdded && context != null) {
                            try {
                                binding.countDownStatic.text = getString(R.string.error)
                            } catch (_: Exception) {}
                        }
                    }
                    .onComplete {
                        if (!isAdded || context == null) return@onComplete
                        try {
                            finishStaticTimer(exercise)
                        } catch (_: Exception) {}
                    }
                    .build()
            }

            else -> {
                binding.imageExerciseThumb.setImageResource(R.drawable.ic_gym_bench_50dp) // Default image

            }
        }
        val lMachine = mDbMachine.getMachine(exercise.exerciseName)
        if (lMachine != null) {
            val imgUtil = ImageUtil()
            ImageUtil.setThumb(
                binding.imageExerciseThumb,
                imgUtil.getThumbPath(lMachine.picture)
            ) // Overwrite image is there is one
        }
        changeExerciseTypeUI(exercise.type)
        updateRecordTable(exercise.exerciseName)
        binding.notesInExercise.setText(exercise.note)
        when (exercise.type) {
            TYPE_STRENGTH -> {
                binding.poidsLabel.visibility = VISIBLE
                binding.unitShow.visibility = VISIBLE
                binding.repsPicker.progress = exercise.repetition
                binding.seriesEdit.setText(exercise.serie.toString())
                binding.restTimeEdit.setText(exercise.secRest.toString())
                binding.poidsEdit.setText(exercise.poids.toString())
                if (exercise.serie > 1) {
                    binding.serieCardView.visibility = VISIBLE
                } else {
                    binding.serieCardView.visibility = GONE
                }
            }

            TYPE_CARDIO -> {
                binding.durationEdit.text =
                    DateConverter.durationToHoursMinutesSecondsStr(exercise.duration)
                binding.distanceEdit.setText(exercise.distance.toString())
                binding.unitDistanceSpinner.setSelection(exercise.distanceUnit, false)
                if (exercise.serie > 1) {
                    binding.serieCardView.visibility = VISIBLE
                } else {
                    binding.serieCardView.visibility = GONE
                }
            }

            TYPE_STATIC -> {
                binding.seriesEdit.setText(exercise.serie.toString())
                binding.secondsEdit.setText(exercise.seconds.toString())
                binding.poidsEdit.setText(exercise.poids.toString())
                binding.restTimeEdit.setText(exercise.secRest.toString())
                if (exercise.poids <= 0.0) {
                    binding.poidsLabel.visibility = GONE
                    binding.poidsEdit.setText("")
                    binding.unitShow.visibility = GONE
                }

                if (exercise.serie > 1) {
                    binding.serieCardView.visibility = VISIBLE
                } else {
                    binding.serieCardView.visibility = GONE
                }
            }
        }
    }

    private fun finishStaticTimer(exercise: ExerciseInProgram) {
        val staticFinishStr =
            getString(R.string.End) + " " + exercise.seconds.toString() + " " + getString(R.string.SecondsLabel_short)
        binding.countDownStatic.text = staticFinishStr
        playSoundWithPriority("playStaticExerciseFinishSound", "staticSound")
    }

    private fun playSoundWithPriority(togglePrefKey: String, soundUriPrefKey: String) {
        val context = context ?: return
        val prefs = context.getSharedPreferences(togglePrefKey, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(togglePrefKey, true)) {
            return
        }

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val focusRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(audioAttributes)
                .setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener { }
                .build()
        } else {
            null
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager?.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager?.requestAudioFocus(
                null,
                AudioManager.STREAM_ALARM,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            )
        }

        val abandonFocus = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager?.abandonAudioFocus(null)
            }
        }

        val mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(audioAttributes)
        }

        try {
            val soundPrefs = context.getSharedPreferences(soundUriPrefKey, Context.MODE_PRIVATE)
            val uriString = soundPrefs.getString(
                soundUriPrefKey,
                RingtoneManager.getDefaultUri(R.raw.chime).toString()
            )
            val myUri: Uri = uriString?.toUri() ?: RingtoneManager.getDefaultUri(R.raw.chime)
            mediaPlayer.setDataSource(context, myUri)
        } catch (e: Exception) {
            try {
                val uri = RingtoneManager.getDefaultUri(R.raw.chime)
                mediaPlayer.setDataSource(context, uri)
            } catch (e2: Exception) {
                e2.printStackTrace()
                abandonFocus()
                return
            }
        }

        mediaPlayer.setOnCompletionListener { mp ->
            abandonFocus()
            mp.release()
        }

        mediaPlayer.setOnErrorListener { mp, _, _ ->
            abandonFocus()
            mp.release()
            true
        }

        try {
            mediaPlayer.prepare()
            mediaPlayer.isLooping = false
            mediaPlayer.start()
        } catch (e: Exception) {
            e.printStackTrace()
            abandonFocus()
            mediaPlayer.release()
        }
    }

    private fun setCurrentMachine(machineStr: String, exerciseType: Int) {
        if (machineStr.isEmpty()) {
            binding.imageExerciseThumb.setImageResource(R.drawable.ic_gym_bench_50dp) // Default image
            binding.minMaxLayout.visibility = GONE
            return
        }
        val lMachine = mDbMachine.getMachine(machineStr)
        if (lMachine == null) {
            binding.exerciseEdit.setText("")
            binding.imageExerciseThumb.setImageResource(R.drawable.ic_gym_bench_50dp) // Default image
            changeExerciseTypeUI(TYPE_STRENGTH)
            updateMinMax(null)
            return
        }

        binding.exerciseEdit.setText(lMachine.name)
        // Update exercise Image
        when (exerciseType) {
            TYPE_CARDIO -> {
                binding.imageExerciseThumb.setImageResource(R.drawable.ic_training_white_50dp)
            }

            TYPE_STATIC -> {
                binding.imageExerciseThumb.setImageResource(R.drawable.ic_static)
            }

            else -> {
                binding.imageExerciseThumb.setImageResource(R.drawable.ic_gym_bench_50dp) // Default image
            }
        }
        binding.imageExerciseThumb.setImageResource(R.drawable.ic_gym_bench_50dp) // Default image
        val imgUtil = ImageUtil()
        ImageUtil.setThumb(
            binding.imageExerciseThumb,
            imgUtil.getThumbPath(lMachine.picture)
        ) // Overwrite image is there is one

        updateRecordTable(lMachine.name)
        changeExerciseTypeUI(exerciseType)

        updateMinMax(lMachine)
        updateLastRecord(lMachine)
    }

    @SuppressLint("SetTextI18n")
    private fun updateMinMax(m: Machine?) {
        var unitStr: String
        var weight: Float
        if (m != null) {
            if (m.type == TYPE_STRENGTH || m.type == TYPE_STATIC) {
                val minValue: Weight? = strengthRecordsDao.getMin(getProfilFromMain(), m)
                if (minValue != null) {
                    binding.minMaxLayout.visibility = VISIBLE
                    if (minValue.storedUnit == UnitConverter.UNIT_LBS) {
                        weight = UnitConverter.KgtoLbs(minValue.storedWeight)
                        unitStr = requireContext().getString(R.string.LbsUnitLabel)
                    } else {
                        weight = minValue.storedWeight
                        unitStr = requireContext().getString(R.string.KgUnitLabel)
                    }
                    val numberFormat = DecimalFormat("#.##")
                    binding.minText.text = numberFormat.format(weight.toDouble()) + " " + unitStr
                    val maxValue: Weight =
                        strengthRecordsDao.getMax(getProfilFromMain(), m) ?: return
                    if (maxValue.storedUnit == UnitConverter.UNIT_LBS) {
                        weight = UnitConverter.KgtoLbs(maxValue.storedWeight)
                        unitStr = requireContext().getString(R.string.LbsUnitLabel)
                    } else {
                        weight = maxValue.storedWeight
                        unitStr = requireContext().getString(R.string.KgUnitLabel)
                    }
                    binding.maxText.text = numberFormat.format(weight.toDouble()) + " " + unitStr
                } else {
                    binding.minText.text = "-"
                    binding.maxText.text = "-"
                    binding.minMaxLayout.visibility = GONE
                }
            } else if (m.type == TYPE_CARDIO) {
                binding.minMaxLayout.visibility = GONE
            }
        } else {
            binding.minText.text = "-"
            binding.maxText.text = "-"
            binding.minMaxLayout.visibility = GONE
        }
    }

    @SuppressLint("SetTextI18n")
    private fun updateLastRecord(m: Machine) {
        val lLastRecord = daoRecord.getLastExerciseRecord(m.id, profile)
        // Default Values
        binding.seriesEdit.setText("1")
        binding.repsPicker.progress = 10
        binding.secondsEdit.setText("60")
        binding.poidsEdit.setText("50")
        binding.distanceEdit.setText("1")
        binding.durationEdit.text = "00:10:00"
        if (lLastRecord != null) {
            if (lLastRecord.type == TYPE_STRENGTH) {
                val lLastBodyBuildingRecord = lLastRecord as Fonte
                if (lLastBodyBuildingRecord.serie > 1) { //only show when more than one to keep interface clean
                    binding.serieCardView.visibility = VISIBLE
                }
                binding.seriesEdit.setText(lLastBodyBuildingRecord.serie.toString())
                binding.repsPicker.progress = lLastBodyBuildingRecord.repetition
                binding.unitShow.text = "kg"
                if (lLastBodyBuildingRecord.unit == UnitConverter.UNIT_LBS)
                    binding.unitShow.text = "Lbs"
                val numberFormat = DecimalFormat("#.##")
                if (lLastBodyBuildingRecord.unit == UnitConverter.UNIT_LBS) binding.poidsEdit.setText(
                    numberFormat.format(
                        UnitConverter.KgtoLbs(lLastBodyBuildingRecord.poids).toDouble()
                    )
                ) else binding.poidsEdit.setText(numberFormat.format(lLastBodyBuildingRecord.poids.toDouble()))
            } else if (lLastRecord.type == TYPE_CARDIO) {
                val lLastCardioRecord = lLastRecord as Cardio
                binding.durationEdit.text =
                    DateConverter.durationToHoursMinutesSecondsStr(lLastCardioRecord.duration)
                binding.unitDistanceSpinner.setSelection(lLastCardioRecord.distanceUnit)
                val numberFormat = DecimalFormat("#.##")
                if (lLastCardioRecord.distanceUnit == UnitConverter.UNIT_MILES) binding.distanceEdit.setText(
                    numberFormat.format(
                        UnitConverter.KmToMiles(lLastCardioRecord.distance).toDouble()
                    )
                ) else binding.distanceEdit.setText(numberFormat.format(lLastCardioRecord.distance.toDouble()))
            } else if (lLastRecord.type == TYPE_STATIC) {
                val lLastStaticRecord = lLastRecord as StaticExercise
                binding.seriesEdit.setText(lLastStaticRecord.serie.toString())
                binding.secondsEdit.setText(lLastStaticRecord.second.toString())
                binding.unitShow.text = "kg"
                if (lLastStaticRecord.unit == UnitConverter.UNIT_LBS)
                    binding.unitShow.text = "Lbs"
                val numberFormat = DecimalFormat("#.##")
                if (lLastStaticRecord.unit == UnitConverter.UNIT_LBS) binding.poidsEdit.setText(
                    numberFormat.format(UnitConverter.KgtoLbs(lLastStaticRecord.poids).toDouble())
                ) else binding.poidsEdit.setText(numberFormat.format(lLastStaticRecord.poids.toDouble()))
            }
        }
    }

    private fun updateRecordTable(exerciseName: String) { // Records from records table
        mainActivity.currentMachine = exerciseName
        requireView().post {
            val c: Cursor?
            val oldCursor: Cursor
            //Get results
            val limitShowedResults = 10
            c = (daoRecord.getAllRecordByMachines(profile, exerciseName, limitShowedResults))
            if (c.count == 0) {
                binding.recordList.adapter = null
            } else {
                if (binding.recordList.adapter == null) {
                    val mTableAdapter = RecordCursorAdapter(
                        mainActivity,
                        c,
                        0,
                        itemClickDeleteRecord,
                        itemClickCopyRecord
                    )
                    mTableAdapter.setFirstColorOdd(lTableColor)
                    binding.recordList.adapter = mTableAdapter
                } else {
                    val mTableAdapter = binding.recordList.adapter as RecordCursorAdapter
                    mTableAdapter.setFirstColorOdd(lTableColor)
                    oldCursor = mTableAdapter.swapCursor(c)
                    oldCursor.close()
                }
            }
        }
    }

    private fun getProfilFromMain(): Profile {
        return mainActivity.currentProfile
    }


    @SuppressLint("SetTextI18n")
    private fun refreshData() {
        daoExerciseInProgram.setProfile(profile)

        if (exercisesFromProgram.isNotEmpty() && currentExerciseOrder < exercisesFromProgram.size) {
            val currentExercise = exercisesFromProgram[currentExerciseOrder]
            setRunningExercise(currentExercise)
            updateRecordTable(currentExercise.exerciseName)
        }
    }

    private fun changeExerciseTypeUI(pType: Int) {
        binding.saveWeight.visibility = GONE
        binding.saveReps.visibility = GONE
        when (pType) {
            TYPE_CARDIO -> {
                binding.repetitionCardView.visibility = GONE
                binding.weightCardView.visibility = GONE
                binding.secondsCardView.visibility = GONE
                binding.distanceCardView.visibility = VISIBLE
                binding.durationCardView.visibility = VISIBLE
                binding.staticFillBackgroundProgress.visibility = GONE
                selectedType = TYPE_CARDIO
            }

            TYPE_STATIC -> {
                binding.repetitionCardView.visibility = GONE
                binding.secondsCardView.visibility = VISIBLE
                binding.weightCardView.visibility = VISIBLE
                binding.restTimeLayout.visibility = VISIBLE
                binding.distanceCardView.visibility = GONE
                binding.durationCardView.visibility = GONE
                binding.staticFillBackgroundProgress.visibility = VISIBLE
                binding.staticFillBackgroundProgress.setOnClickListener(clickStaticTimer)
                binding.staticFillBackgroundProgress.setOnLongClickListener(clickResetStaticTimer)
                binding.resetStaticTimerButton.setOnClickListener(clickStaticReset)
                selectedType = TYPE_STATIC
            }

            TYPE_STRENGTH -> {
                binding.repetitionCardView.visibility = VISIBLE
                binding.secondsCardView.visibility = GONE
                binding.weightCardView.visibility = VISIBLE
                binding.restTimeLayout.visibility = VISIBLE
                binding.distanceCardView.visibility = GONE
                binding.durationCardView.visibility = GONE
                binding.staticFillBackgroundProgress.visibility = GONE
                selectedType = TYPE_STRENGTH
            }

            else -> {
                binding.serieCardView.visibility = GONE
                binding.repetitionCardView.visibility = VISIBLE
                binding.secondsCardView.visibility = GONE
                binding.weightCardView.visibility = VISIBLE
                binding.restTimeLayout.visibility = VISIBLE
                binding.distanceCardView.visibility = GONE
                binding.durationCardView.visibility = GONE
                binding.staticFillBackgroundProgress.visibility = GONE
                selectedType = TYPE_STRENGTH
            }
        }
    }

    private fun saveSharedParams() {
        val sharedPref = activity?.getPreferences(Context.MODE_PRIVATE)
        sharedPref?.edit {
            this.putString("restTime", binding.restTimeEdit.text.toString())
//        editor?.putBoolean("restCheck", restTimeCheck.isChecked)
            this.putBoolean("showDetails", binding.restControlLayout.isShown)
        }
    }

    private fun restoreSharedParams() {
        val sharedPref = requireActivity().getPreferences(Context.MODE_PRIVATE)
        binding.restTimeEdit.setText(sharedPref?.getString("restTime", ""))
//        restTimeCheck.isChecked = sharedPref!!.getBoolean("restCheck", true)
    }

    private fun hideKeyboard() {
        try {
            val imm =
                requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(requireView().windowToken, 0)
        } catch (ex: Exception) {
            Timber.d(ex, "EX %s", ex.message)
        }
    }

    companion object {
        /**
         * Create a new instance of DetailsFragment, initialized to
         * show the text at 'index'.
         */
        fun newInstance(name: String?, id: Int): ProgramRunner {
            val f = ProgramRunner()
            val args = Bundle()
            args.putString("name", name)
            args.putInt("id", id)
            f.arguments = args
            return f
        }
    }
}
