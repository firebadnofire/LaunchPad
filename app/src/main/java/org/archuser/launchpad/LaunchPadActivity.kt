package org.archuser.launchpad

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.Collator
import java.util.Locale
import java.util.concurrent.Executors

class LaunchPadActivity : ComponentActivity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var acceptAppClicksAfterMillis = 0L
    private lateinit var appAdapter: AppAdapter
    private lateinit var searchButton: ImageButton
    private lateinit var searchInput: EditText
    private var allApps: List<LaunchableApp> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        acceptAppClicksAfterMillis = SystemClock.uptimeMillis() + STARTUP_CLICK_GUARD_MILLIS
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        configureWindow()
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (searchInput.visibility == View.VISIBLE) {
                        closeSearch()
                    } else {
                        finishWithoutAnimation()
                    }
                }
            },
        )

        appAdapter = AppAdapter(::launchApp)
        val contentView = buildContentView()
        setContentView(contentView)
        contentView.setOnApplyWindowInsetsListener { view, insets ->
            updateSearchInsets(insets)
            view.onApplyWindowInsets(insets)
        }
        contentView.post { hideSystemBars() }

        val cached = cachedApps
        if (cached != null) {
            submitApps(cached)
        } else {
            loadApps()
        }
    }

    @Suppress("DEPRECATION")
    private fun configureWindow() {
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                )
        } else {
            window.setDecorFitsSystemWindows(false)
        }
    }

    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.decorView.windowInsetsController?.let { controller ->
                controller.hide(WindowInsets.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }

    private fun updateSearchInsets(insets: WindowInsets) {
        val bottomInset = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val imeBottom = insets.getInsets(WindowInsets.Type.ime()).bottom
            val systemBottom = insets.getInsets(WindowInsets.Type.systemBars()).bottom
            maxOf(imeBottom, systemBottom)
        } else {
            @Suppress("DEPRECATION")
            insets.systemWindowInsetBottom
        }
        val bottomMargin = dp(22) + bottomInset

        (searchInput.layoutParams as FrameLayout.LayoutParams).apply {
            this.bottomMargin = bottomMargin
            searchInput.layoutParams = this
        }
        (searchButton.layoutParams as FrameLayout.LayoutParams).apply {
            this.bottomMargin = bottomMargin
            searchButton.layoutParams = this
        }
    }

    private fun buildContentView(): View {
        val root = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(Color.TRANSPARENT)
        }

        root.addView(
            View(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(0x66000000)
            },
        )

        root.addView(
            RecyclerView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                clipToPadding = false
                setPadding(dp(18), dp(28), dp(18), dp(28))
                itemAnimator = null
                layoutManager = LinearLayoutManager(this@LaunchPadActivity)
                adapter = appAdapter
                overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                setHasFixedSize(true)
            },
        )

        searchInput = EditText(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52),
                Gravity.BOTTOM,
            ).apply {
                leftMargin = dp(18)
                rightMargin = dp(86)
                bottomMargin = dp(22)
            }
            visibility = View.GONE
            setSingleLine(true)
            hint = "Search apps"
            setTextColor(Color.WHITE)
            setHintTextColor(0xAAFFFFFF.toInt())
            textSize = 18f
            background = searchBackground()
            setPadding(dp(18), 0, dp(18), 0)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            addTextChangedListener(
                object : TextWatcher {
                    override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit

                    override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {
                        applySearch(text?.toString().orEmpty())
                    }

                    override fun afterTextChanged(text: Editable?) = Unit
                },
            )
        }
        root.addView(searchInput)

        searchButton = ImageButton(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(52), dp(52), Gravity.BOTTOM or Gravity.END).apply {
                rightMargin = dp(18)
                bottomMargin = dp(22)
            }
            setImageResource(R.drawable.ic_search_24)
            setColorFilter(Color.WHITE)
            background = searchButtonBackground()
            isClickable = true
            isFocusable = true
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = "Search apps"
            setOnClickListener { openSearch() }
        }
        root.addView(searchButton)

        return root
    }

    private fun loadApps() {
        appLoader.execute {
            val apps = queryLaunchableApps()
            cachedApps = apps
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    submitApps(apps)
                }
            }
        }
    }

    private fun submitApps(apps: List<LaunchableApp>) {
        allApps = apps
        applySearch(searchInput.text?.toString().orEmpty())
    }

    private fun openSearch() {
        searchInput.visibility = View.VISIBLE
        searchInput.requestFocus()
        searchButton.visibility = View.GONE
        showKeyboard(searchInput)
    }

    private fun closeSearch() {
        searchInput.text.clear()
        searchInput.visibility = View.GONE
        searchButton.visibility = View.VISIBLE
        hideKeyboard(searchInput)
        appAdapter.submitList(allApps)
    }

    private fun applySearch(query: String) {
        val normalizedQuery = query.trim().lowercase(Locale.getDefault())
        val filteredApps = if (normalizedQuery.isEmpty()) {
            allApps
        } else {
            allApps.filter { app ->
                app.label.lowercase(Locale.getDefault()).contains(normalizedQuery)
            }
        }
        appAdapter.submitList(filteredApps)
    }

    private fun showKeyboard(view: View) {
        view.post {
            getSystemService(InputMethodManager::class.java).showSoftInput(
                view,
                InputMethodManager.SHOW_IMPLICIT,
            )
        }
    }

    private fun hideKeyboard(view: View) {
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun searchBackground(): Drawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(8).toFloat()
            setColor(0x99000000.toInt())
            setStroke(dp(1), 0x55FFFFFF)
        }
    }

    private fun searchButtonBackground(): Drawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0x99000000.toInt())
            setStroke(dp(1), 0x55FFFFFF)
        }
    }

    private fun queryLaunchableApps(): List<LaunchableApp> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, 0)
        }

        val collator = Collator.getInstance(Locale.getDefault())
        collator.strength = Collator.PRIMARY

        val appComparator = Comparator<LaunchableApp> { first, second ->
            val labelResult = collator.compare(first.label, second.label)
            if (labelResult != 0) {
                labelResult
            } else {
                compareValuesBy(first, second, LaunchableApp::packageName, LaunchableApp::activityName)
            }
        }

        // Exclude the Launch Pad app itself from the list so it doesn't appear
        // when users open the drawer.
        // `packageName` refers to this Activity's package, which is the
        // application's ID (org.archuser.launchpad).
        return activities
            .asSequence()
            .mapNotNull(::toLaunchableApp)
            .filterNot { it.packageName == packageName }
            .sortedWith(appComparator)
            .toList()
    }

    private fun toLaunchableApp(resolveInfo: ResolveInfo): LaunchableApp? {
        val activityInfo = resolveInfo.activityInfo ?: return null
        val label = resolveInfo.loadLabel(packageManager)?.toString()?.trim()
            ?: activityInfo.name.substringAfterLast('.')
        if (label.isEmpty()) return null

        return LaunchableApp(
            label = label,
            icon = resolveInfo.loadIcon(packageManager),
            packageName = activityInfo.packageName,
            activityName = activityInfo.name,
        )
    }

    private fun launchApp(app: LaunchableApp) {
        if (SystemClock.uptimeMillis() < acceptAppClicksAfterMillis) {
            return
        }

        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.packageName, app.activityName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

        try {
            startActivity(intent)
            finishWithoutAnimation()
        } catch (error: RuntimeException) {
            appAdapter.remove(app)
        }
    }

    private fun finishWithoutAnimation() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    companion object {
        private const val STARTUP_CLICK_GUARD_MILLIS = 450L
        private val appLoader = Executors.newSingleThreadExecutor()

        @Volatile
        private var cachedApps: List<LaunchableApp>? = null
    }
}

private data class LaunchableApp(
    val label: String,
    val icon: Drawable,
    val packageName: String,
    val activityName: String,
) {
    val stableId: Long = "$packageName/$activityName".hashCode().toLong()
}

private class AppAdapter(
    private val onAppClick: (LaunchableApp) -> Unit,
) : RecyclerView.Adapter<AppViewHolder>() {
    private val apps = mutableListOf<LaunchableApp>()

    init {
        setHasStableIds(true)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        return AppViewHolder(parent)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        holder.bind(apps[position], onAppClick)
    }

    override fun getItemCount(): Int = apps.size

    override fun getItemId(position: Int): Long = apps[position].stableId

    fun submitList(items: List<LaunchableApp>) {
        apps.clear()
        apps.addAll(items)
        notifyDataSetChanged()
    }

    fun remove(item: LaunchableApp) {
        val index = apps.indexOf(item)
        if (index >= 0) {
            apps.removeAt(index)
            notifyItemRemoved(index)
        }
    }
}

private class AppViewHolder(parent: ViewGroup) : RecyclerView.ViewHolder(
    LinearLayout(parent.context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isFocusable = true
        isClickable = true
        minimumHeight = parent.dp(64)
        setPadding(parent.dp(8), parent.dp(8), parent.dp(8), parent.dp(8))
        layoutParams = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            parent.dp(64),
        )

        addView(
            ImageView(context).apply {
                id = ICON_ID
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                layoutParams = LinearLayout.LayoutParams(parent.dp(44), parent.dp(44))
            },
        )

        addView(
            TextView(context).apply {
                id = LABEL_ID
                setTextColor(Color.WHITE)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                isSingleLine = true
                includeFontPadding = false
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f,
                ).apply {
                    marginStart = parent.dp(18)
                }
            },
        )
    },
) {
    private val iconView: ImageView = itemView.findViewById(ICON_ID)
    private val labelView: TextView = itemView.findViewById(LABEL_ID)

    fun bind(app: LaunchableApp, onAppClick: (LaunchableApp) -> Unit) {
        iconView.setImageDrawable(app.icon)
        labelView.text = app.label
        itemView.contentDescription = app.label
        // Normal tap launches the app
        itemView.setOnClickListener { onAppClick(app) }
        // Long press shows an "App Info" dialog with an info icon
        itemView.setOnLongClickListener {
            showAppInfoDialog(itemView.context, app)
            true
        }
    }

    private companion object {
        const val ICON_ID = 1
        const val LABEL_ID = 2
    }
}

private fun View.dp(value: Int): Int {
    return (value * resources.displayMetrics.density).toInt()
}

// Helper to display an app-info dialog on long-press.
private fun showAppInfoDialog(context: android.content.Context, app: LaunchableApp) {
    android.app.AlertDialog.Builder(context).apply {
        setTitle(app.label)
        setIcon(android.R.drawable.ic_menu_info_details)
        setPositiveButton("App Info") { _, _ -> openAppInfo(context, app) }
        setNegativeButton("Cancel", null)
        show()
    }
}

private fun openAppInfo(context: android.content.Context, app: LaunchableApp) {
    val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
    intent.data = android.net.Uri.parse("package:${app.packageName}")
    intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
