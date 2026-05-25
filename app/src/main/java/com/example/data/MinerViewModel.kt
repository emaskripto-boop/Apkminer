package com.example.data

import android.app.Application
import android.content.Context
import java.util.Locale
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.random.Random

data class LiveNotification(
    val id: Long = System.nanoTime(),
    val title: String,
    val message: String,
    val type: String, // "MINING", "MIGRATION", "WITHDRAWAL", "UPGRADE"
    val timestamp: Long = System.currentTimeMillis()
)

class MinerViewModel(
    application: Application,
    private val repository: MinerRepository
) : AndroidViewModel(application) {

    // UI exposed states
    val walletState: StateFlow<WalletState?> = repository.walletState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val transactions: StateFlow<List<MiningTransaction>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val nodes: StateFlow<List<MinerNode>> = repository.allNodes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Live Real-Time Notifications Flow for UI overlay
    private val _notifications = MutableStateFlow<List<LiveNotification>>(emptyList())
    val notifications: StateFlow<List<LiveNotification>> = _notifications.asStateFlow()

    // Withdrawal Status Flow
    private val _withdrawalStatus = MutableStateFlow<WithdrawalState>(WithdrawalState.Idle)
    val withdrawalStatus: StateFlow<WithdrawalState> = _withdrawalStatus.asStateFlow()

    // Migration Status Flow
    private val _migrationStatus = MutableStateFlow<MigrationState>(MigrationState.Idle)
    val migrationStatus: StateFlow<MigrationState> = _migrationStatus.asStateFlow()

    // Active block progress (0.0 to 1.0)
    private val _blockProgress = MutableStateFlow(0f)
    val blockProgress: StateFlow<Float> = _blockProgress.asStateFlow()

    // Debugging and simulation acceleration: 1x, 60x, 300x, 3600x
    private val _speedMultiplier = MutableStateFlow(1)
    val speedMultiplier: StateFlow<Int> = _speedMultiplier.asStateFlow()

    fun setSpeedMultiplier(multiplier: Int) {
        _speedMultiplier.value = multiplier
        triggerNotification(
            "Simulasi Dipercepat",
            "Kecepatan simulasi diatur ke ${multiplier}x normal.",
            "UPGRADE"
        )
    }

    private var miningJob: Job? = null
    private val context = application.applicationContext

    init {
        viewModelScope.launch {
            repository.populateDefaultNodesIfNeeded()
            var state = repository.getWalletStateDirect()
            if (state.referralCode.isEmpty()) {
                val allowedChars = ('A'..'Z') + ('0'..'9')
                val code = "IDR-" + (1..5).map { allowedChars.random() }.joinToString("")
                state = state.copy(referralCode = code)
                repository.updateWalletState(state)
            }
            val now = System.currentTimeMillis()
            
            if (state.isMiningActive) {
                if (now >= state.miningSessionEndTime) {
                    // Session completed while user was away
                    val elapsedMs = state.miningSessionEndTime - state.lastAccumulateTime
                    val reward = if (elapsedMs > 0 && state.lastAccumulateTime > 0) {
                        (elapsedMs / 1000.0) * 8.5 * (state.currentHashRate / 0.5)
                    } else 0.0
                    
                    val nextImmi = state.immigrationBalance + reward
                    val nextTotal = state.totalMined + reward
                    
                    repository.updateWalletState(state.copy(
                        isMiningActive = false,
                        immigrationBalance = nextImmi,
                        totalMined = nextTotal,
                        lastAccumulateTime = state.miningSessionEndTime
                    ))
                    
                    repository.insertTransaction(
                        MiningTransaction(
                            type = "MINING",
                            amount = reward,
                            label = "Sesi Tambang 24H Selesai",
                            details = "Penambangan cloud otomatis sukses",
                            status = "SUCCESS"
                        )
                    )
                } else {
                    // Session still active, credit the time elapsed while offline first
                    val elapsedMs = now - state.lastAccumulateTime
                    val reward = if (elapsedMs > 0 && state.lastAccumulateTime > 0) {
                        (elapsedMs / 1000.0) * 8.5 * (state.currentHashRate / 0.5)
                    } else 0.0
                    
                    val nextImmi = state.immigrationBalance + reward
                    val nextTotal = state.totalMined + reward
                    
                    repository.updateWalletState(state.copy(
                        immigrationBalance = nextImmi,
                        totalMined = nextTotal,
                        lastAccumulateTime = now
                    ))
                    
                    startMiningLoop()
                }
            }
        }
    }

    // Start or stop mining toggle
    fun toggleMining() {
        viewModelScope.launch {
            val currentState = repository.getWalletStateDirect()
            val nextActive = !currentState.isMiningActive
            val now = System.currentTimeMillis()
            
            if (nextActive) {
                // If previous 24h session finished or expired, start a brand new one
                val hasExpired = currentState.miningSessionEndTime <= now
                val newEndTime = if (hasExpired) {
                    now + 24 * 60 * 60 * 1000L
                } else {
                    currentState.miningSessionEndTime
                }
                
                val updatedState = currentState.copy(
                    isMiningActive = true,
                    miningSessionEndTime = newEndTime,
                    lastAccumulateTime = now
                )
                repository.updateWalletState(updatedState)
                
                triggerNotification(
                    "Sesi Tambang Aktif",
                    "Mesin tambang berjalan otomatis untuk jangka 24 jam ke depan.",
                    "MINING"
                )
                startMiningLoop()
            } else {
                // Stopped manually, credit accrued rewards up to this second
                val elapsedMs = now - currentState.lastAccumulateTime
                val reward = if (elapsedMs > 0 && currentState.lastAccumulateTime > 0) {
                    (elapsedMs / 1000.0) * 8.5 * (currentState.currentHashRate / 0.5)
                } else 0.0
                
                val nextImmi = currentState.immigrationBalance + reward
                val nextTotal = currentState.totalMined + reward
                
                val updatedState = currentState.copy(
                    isMiningActive = false,
                    immigrationBalance = nextImmi,
                    totalMined = nextTotal,
                    lastAccumulateTime = now
                )
                repository.updateWalletState(updatedState)
                
                miningJob?.cancel()
                _blockProgress.value = 0f
                
                triggerNotification(
                    "Mesin Jeda Sementara",
                    "Mesin penambangan dijeda. Koin aman di penampungan.",
                    "MINING"
                )
            }
        }
    }

    private fun startMiningLoop() {
        miningJob?.cancel()
        miningJob = viewModelScope.launch {
            while (true) {
                delay(1000L) // Process once every second
                val now = System.currentTimeMillis()
                val currentState = repository.getWalletStateDirect()
                
                if (!currentState.isMiningActive) {
                    break
                }
                
                if (now >= currentState.miningSessionEndTime) {
                    // 24 Hour session complete!
                    val elapsedMs = currentState.miningSessionEndTime - currentState.lastAccumulateTime
                    val reward = if (elapsedMs > 0 && currentState.lastAccumulateTime > 0) {
                        (elapsedMs / 1000.0) * 8.5 * (currentState.currentHashRate / 0.5)
                    } else 0.0
                    
                    val nextImmi = currentState.immigrationBalance + reward
                    val nextTotal = currentState.totalMined + reward
                    
                    repository.updateWalletState(currentState.copy(
                        isMiningActive = false,
                        immigrationBalance = nextImmi,
                        totalMined = nextTotal,
                        lastAccumulateTime = currentState.miningSessionEndTime
                    ))
                    
                    _blockProgress.value = 1.0f
                    
                    repository.insertTransaction(
                        MiningTransaction(
                            type = "MINING",
                            amount = reward,
                            label = "Sesi Tambang 24H Selesai",
                            details = "Menggunakan speed %.1f MH/s".format(currentState.currentHashRate),
                            status = "SUCCESS"
                        )
                    )
                    
                    triggerNotification(
                        "Sesi Tambang Selesai!",
                        "Akumulasi sukses. Ditambang +Rp%,.0f masuk ke Dompet Imigrasi".format(reward),
                        "MINING"
                    )
                    triggerBuzz()
                    break
                } else {
                    // Mining is active. Accumulate reward in real time with support for speedMultiplier
                    val elapsedMs = now - currentState.lastAccumulateTime
                    if (elapsedMs >= 1000L) {
                        val mult = _speedMultiplier.value
                        val simulatedElapsedMs = elapsedMs * mult
                        val elapsedSeconds = simulatedElapsedMs / 1000.0
                        // rate: Rp 8.5 per sec per 0.5 MH/s
                        val reward = elapsedSeconds * 8.5 * (currentState.currentHashRate / 0.5)
                        
                        val nextImmi = currentState.immigrationBalance + reward
                        val nextTotal = currentState.totalMined + reward
                        
                        // Shift end time closer to simulate faster countdown!
                        val shiftedEndTime = currentState.miningSessionEndTime - (elapsedMs * (mult - 1))
                        
                        repository.updateWalletState(currentState.copy(
                            immigrationBalance = nextImmi,
                            totalMined = nextTotal,
                            lastAccumulateTime = now,
                            miningSessionEndTime = shiftedEndTime
                        ))
                    }
                    
                    // Progress computed as completion percentage of the 24-hour cycle
                    val totalDurationMs = 24 * 60 * 60 * 1000.0
                    val remainingMs = currentState.miningSessionEndTime - now
                    val completionPct = (1.0 - (remainingMs.toDouble() / totalDurationMs)).coerceIn(0.0, 1.0).toFloat()
                    _blockProgress.value = completionPct
                    
                    // Periodically solve blocks to keep user highly engaged with real transactions in history
                    if (Random.nextInt(18) == 0) {
                        val blockNum = Random.nextInt(400000, 999999)
                        val solvedReward = 25.0 * (currentState.currentHashRate / 0.5)
                        
                        repository.insertTransaction(
                            MiningTransaction(
                                type = "MINING",
                                amount = solvedReward,
                                label = "Blok #$blockNum Terpecahkan!",
                                details = "Konsensus Hash sukses | +.Rp%,.0f".format(solvedReward),
                                status = "SUCCESS"
                            )
                        )
                        
                        triggerNotification(
                            "Blok #$blockNum Terbuka",
                            "Hash koin IDR valid! +Rp%,.0f masuk penampungan.".format(solvedReward),
                            "MINING"
                        )
                        triggerBuzz()
                    }
                }
            }
        }
    }

    // Migrate Temporary Holding Coin to Main Wallet
    fun executeMigration() {
        if (_migrationStatus.value is MigrationState.Processing) return

        viewModelScope.launch {
            val currentState = repository.getWalletStateDirect()
            val amountToMigrate = currentState.immigrationBalance
            
            if (amountToMigrate <= 0.0) {
                triggerNotification("Gagal Migrasi", "Tidak ada koin di Dompet Imigrasi untuk dipindahkan.", "MIGRATION")
                return@launch
            }

            _migrationStatus.value = MigrationState.Processing("0%")
            delay(1000)
            _migrationStatus.value = MigrationState.Processing("40% - Re-Enkripsi Hash")
            delay(1000)
            _migrationStatus.value = MigrationState.Processing("85% - Konsensus Validasi")
            delay(1000)

            // Database Operations
            val nextImmigration = 0.0
            val nextMain = currentState.mainBalance + amountToMigrate
            
            repository.updateWalletState(currentState.copy(
                immigrationBalance = nextImmigration,
                mainBalance = nextMain
            ))

            // Log Transaction
            repository.insertTransaction(
                MiningTransaction(
                    type = "MIGRATION",
                    amount = amountToMigrate,
                    label = "Migrasi Blok Penampungan",
                    details = "Ditransfer ke Wallet Utama",
                    status = "SUCCESS"
                )
            )

            _migrationStatus.value = MigrationState.Success(amountToMigrate)
            
            triggerNotification(
                "Migrasi Sukses!",
                "Rp%,.0f IDR dipindahkan aman ke Dompet Utama.".format(amountToMigrate),
                "MIGRATION"
            )
            triggerBuzz()
            
            delay(3000)
            _migrationStatus.value = MigrationState.Idle
        }
    }

    // Purchase Node / Upgrade Hashrate
    fun purchaseNodeUpgrade(node: MinerNode) {
        viewModelScope.launch {
            val currentState = repository.getWalletStateDirect()
            
            // Node works by purchasing with mainBalance
            if (currentState.mainBalance < node.cost) {
                triggerNotification(
                    "Saldo Tidak Cukup",
                    "Upgrade memerlukan Rp%,.0f IDR di Dompet Utama.".format(node.cost),
                    "UPGRADE"
                )
                return@launch
            }

            // Deduct cost from Main Wallet
            val nextMainBalance = currentState.mainBalance - node.cost
            // Increase global hashrate
            val nextHashRate = currentState.currentHashRate + node.hashRatePower
            
            // Save state
            repository.updateWalletState(currentState.copy(
                mainBalance = nextMainBalance,
                currentHashRate = nextHashRate
            ))

            // Update local node count in DB
            val updatedNode = node.copy(count = node.count + 1)
            repository.updateNode(updatedNode)

            // Log Transaction
            repository.insertTransaction(
                MiningTransaction(
                    type = "UPGRADE",
                    amount = node.cost,
                    label = "Upgrade: " + node.name,
                    details = "Kecepatan +%.1f MH/s".format(node.hashRatePower),
                    status = "SUCCESS"
                )
            )

            triggerNotification(
                "Node Diupgrade!",
                "Membeli ${node.name}. Kecepatan naik ke %.1f MH/s".format(nextHashRate),
                "UPGRADE"
            )
            triggerBuzz()
        }
    }

    // Process Withdrawal
    fun executeWithdrawal(walletName: String, phoneNumber: String, amountString: String) {
        if (_withdrawalStatus.value is WithdrawalState.Processing) return

        val amount = amountString.replace(".", "").replace(",", "").toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            triggerNotification("Gagal Penarikan", "Format nominal penarikan salah.", "WITHDRAWAL")
            return
        }

        if (phoneNumber.length < 9) {
            triggerNotification("Gagal Penarikan", "Nomor ponsel dompet digital tidak valid.", "WITHDRAWAL")
            return
        }

        viewModelScope.launch {
            val currentState = repository.getWalletStateDirect()
            if (currentState.mainBalance < amount) {
                triggerNotification(
                    "Penarikan Gagal",
                    "Ke baki Dompet Utama tidak mencukupi untuk menarik Rp%,.0f IDR.".format(amount),
                    "WITHDRAWAL"
                )
                return@launch
            }

            // Execute processing sequence
            _withdrawalStatus.value = WithdrawalState.Processing("Membangun Jaringan Gerbang Dompet...")
            delay(1200)
            _withdrawalStatus.value = WithdrawalState.Processing("Melakukan Handshake Secure API...")
            delay(1000)
            _withdrawalStatus.value = WithdrawalState.Processing("Verifikasi Akun $walletName ($phoneNumber)...")
            delay(1000)
            _withdrawalStatus.value = WithdrawalState.Processing("Disposisi Instan Dana IDR...")
            delay(800)

            // Update Database Wallet
            val nextMainBalance = currentState.mainBalance - amount
            repository.updateWalletState(currentState.copy(mainBalance = nextMainBalance))

            // Log withdrawal transaction
            val tx = MiningTransaction(
                type = "WITHDRAWAL",
                amount = amount,
                label = "Tarik Saldo ($walletName)",
                details = "$phoneNumber | Instan E-Wallet",
                status = "SUCCESS"
            )
            repository.insertTransaction(tx)

            val receipt = InstantReceipt(
                txId = Random.nextInt(1000000, 9999999).toString(),
                gateway = walletName,
                phoneNumber = phoneNumber,
                amount = amount,
                fee = 0.0,
                timestamp = System.currentTimeMillis()
            )

            _withdrawalStatus.value = WithdrawalState.Success(receipt)

            triggerNotification(
                "Penarikan Berhasil!",
                "Instan Rp%,.0f IDR dikirim ke $walletName $phoneNumber".format(amount),
                "WITHDRAWAL"
            )
            triggerBuzz()
        }
    }

    fun dismissReceipt() {
        _withdrawalStatus.value = WithdrawalState.Idle
    }

    // Helper to generate custom floating Top Notification Alert banner
    private fun triggerNotification(title: String, message: String, type: String) {
        val nextInApp = LiveNotification(title = title, message = message, type = type)
        _notifications.update { currentList ->
            // Limit in-app banner buffer to last 3 alerts
            (listOf(nextInApp) + currentList).take(3)
        }
        
        // Auto dismiss banner after 5.5 seconds
        viewModelScope.launch {
            delay(5500)
            _notifications.update { currentList ->
                currentList.filter { it.id != nextInApp.id }
            }
        }
    }

    fun dismissNotification(id: Long) {
        _notifications.update { current -> current.filter { it.id != id } }
    }

    // Trigger phone Vibration Haptic Feedback for premium feel
    private fun triggerBuzz() {
        try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(100)
                }
            }
        } catch (e: Exception) {
            // Ignore if vibration fails or lacks permission
        }
    }

    fun claimReferral(code: String) {
        val cleanCode = code.trim().uppercase(Locale.ROOT)
        viewModelScope.launch {
            val state = repository.getWalletStateDirect()
            if (state.referralCode == cleanCode) {
                triggerNotification(
                    "Rujukan Gagal",
                    "Anda tidak bisa memasukkan kode rujukan Anda sendiri.",
                    "WITHDRAWAL"
                )
                return@launch
            }
            if (state.referredBy.isNotEmpty()) {
                triggerNotification(
                    "Rujukan Gagal",
                    "Anda sudah menggunakan kode rujukan sebelumnya.",
                    "WITHDRAWAL"
                )
                return@launch
            }
            if (cleanCode.length < 5) {
                triggerNotification(
                    "Format Salah",
                    "Kode rujukan tidak valid.",
                    "WITHDRAWAL"
                )
                return@launch
            }
            
            val bonusAmt = 15000.0
            val boostAmt = 0.2
            val nextMain = state.mainBalance + bonusAmt
            val nextHash = state.currentHashRate + boostAmt
            
            repository.updateWalletState(state.copy(
                referredBy = cleanCode,
                mainBalance = nextMain,
                currentHashRate = nextHash
            ))
            
            repository.insertTransaction(
                MiningTransaction(
                    type = "MIGRATION",
                    amount = bonusAmt,
                    label = "Klaim Rujukan",
                    details = "Menggunakan kode: $cleanCode (+0.2 MH/s)",
                    status = "SUCCESS"
                )
            )
            
            triggerNotification(
                "Klaim Rujukan Sukses!",
                "Berhasil klaim rujukan $cleanCode! Bonus +Rp15.000 & +0.2 MH/s.",
                "UPGRADE"
            )
            triggerBuzz()
        }
    }

    fun simulateReferralJoined() {
        viewModelScope.launch {
            val state = repository.getWalletStateDirect()
            val names = listOf("Budi Santoso", "Siti Rahma", "Rian Wijaya", "Dewi Lestari", "Andi Perkasa", "Mega Utami")
            val selectedName = names.random()
            
            val bonusEarned = 20000.0
            val nextCount = state.referralCount + 1
            val nextBonus = state.referralBonusEarned + bonusEarned
            val nextMain = state.mainBalance + bonusEarned
            
            repository.updateWalletState(state.copy(
                referralCount = nextCount,
                referralBonusEarned = nextBonus,
                mainBalance = nextMain
            ))
            
            repository.insertTransaction(
                MiningTransaction(
                    type = "MIGRATION",
                    amount = bonusEarned,
                    label = "Rujukan Aktif: $selectedName",
                    details = "Teman Anda join menggunakan kode Anda.",
                    status = "SUCCESS"
                )
            )
            
            triggerNotification(
                "Teman Bergabung!",
                "$selectedName berpartisipasi! Bonus +Rp20.000 masuk Dompet.",
                "UPGRADE"
            )
            triggerBuzz()
        }
    }

    override fun onCleared() {
        super.onCleared()
        miningJob?.cancel()
    }
}

// Sealed status classes
sealed interface WithdrawalState {
    object Idle : WithdrawalState
    data class Processing(val step: String) : WithdrawalState
    data class Success(val receipt: InstantReceipt) : WithdrawalState
}

sealed interface MigrationState {
    object Idle : MigrationState
    data class Processing(val step: String) : MigrationState
    data class Success(val amount: Double) : MigrationState
}

data class InstantReceipt(
    val txId: String,
    val gateway: String,
    val phoneNumber: String,
    val amount: Double,
    val fee: Double,
    val timestamp: Long
)

// ViewModel ViewModelProvider.Factory implementation
class MinerViewModelFactory(
    private val application: Application,
    private val repository: MinerRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MinerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MinerViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
