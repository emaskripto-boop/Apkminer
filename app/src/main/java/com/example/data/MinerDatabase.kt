package com.example.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "wallet_state")
data class WalletState(
    @PrimaryKey val id: Int = 1,
    val immigrationBalance: Double = 0.0,
    val mainBalance: Double = 0.0,
    val totalMined: Double = 0.0,
    val currentHashRate: Double = 0.5, // Total Hashrate (MH/s)
    val isMiningActive: Boolean = false,
    val miningSessionEndTime: Long = 0L,
    val lastAccumulateTime: Long = 0L,
    val referralCode: String = "",
    val referredBy: String = "",
    val referralCount: Int = 0,
    val referralBonusEarned: Double = 0.0
)

@Entity(tableName = "transactions")
data class MiningTransaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val type: String, // "MINING", "MIGRATION", "WITHDRAWAL"
    val amount: Double,
    val label: String,
    val details: String,
    val status: String, // "SUCCESS", "PENDING", "FAILED"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "miner_nodes")
data class MinerNode(
    @PrimaryKey val id: String,
    val name: String,
    val cost: Double,
    val hashRatePower: Double, // MH/s added by this node
    val count: Int = 0
)

@Dao
interface MinerDao {
    @Query("SELECT * FROM wallet_state WHERE id = 1")
    fun getWalletStateFlow(): Flow<WalletState?>

    @Query("SELECT * FROM wallet_state WHERE id = 1")
    suspend fun getWalletState(): WalletState?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWalletState(state: WalletState)

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT 50")
    fun getAllTransactionsFlow(): Flow<List<MiningTransaction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: MiningTransaction)

    @Query("SELECT * FROM miner_nodes")
    fun getAllNodesFlow(): Flow<List<MinerNode>>

    @Query("SELECT * FROM miner_nodes")
    suspend fun getAllNodes(): List<MinerNode>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNode(node: MinerNode)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNodes(nodes: List<MinerNode>)
}

@Database(entities = [WalletState::class, MiningTransaction::class, MinerNode::class], version = 4, exportSchema = false)
abstract class MinerDatabase : RoomDatabase() {
    abstract fun minerDao(): MinerDao

    companion object {
        @Volatile
        private var INSTANCE: MinerDatabase? = null

        fun getDatabase(context: Context): MinerDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MinerDatabase::class.java,
                    "miner_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class MinerRepository(private val dao: MinerDao) {
    val walletState: Flow<WalletState?> = dao.getWalletStateFlow()
    val allTransactions: Flow<List<MiningTransaction>> = dao.getAllTransactionsFlow()
    val allNodes: Flow<List<MinerNode>> = dao.getAllNodesFlow()

    suspend fun getWalletStateDirect(): WalletState {
        return dao.getWalletState() ?: WalletState().also {
            dao.insertWalletState(it)
        }
    }

    suspend fun updateWalletState(state: WalletState) {
        dao.insertWalletState(state)
    }

    suspend fun insertTransaction(tx: MiningTransaction) {
        dao.insertTransaction(tx)
    }

    suspend fun updateNode(node: MinerNode) {
        dao.insertNode(node)
    }

    suspend fun populateDefaultNodesIfNeeded() {
        val existing = dao.getAllNodes()
        if (existing.isEmpty()) {
            val defaults = listOf(
                MinerNode("CPU_BASIC", "CPU Miner v1", 8000.0, 0.5, 1),
                MinerNode("GPU_GTX", "GPU Rig GTX 1080", 35000.0, 2.5, 0),
                MinerNode("ASIC_S19", "ASIC Miner S19 PRO", 150000.0, 12.0, 0),
                MinerNode("CLOUD_QUANTUM", "Server Quantum Cloud", 600000.0, 75.0, 0)
            )
            dao.insertNodes(defaults)
        }
    }
}
