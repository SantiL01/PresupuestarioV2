package com.example.presupuestariov2.data.repository;

import android.content.Context;
import android.util.Log;

import com.example.presupuestariov2.data.local.AppDatabase;
import com.example.presupuestariov2.data.local.BudgetDao;
import com.example.presupuestariov2.data.local.BudgetEntity;
import com.example.presupuestariov2.data.local.BudgetItemEntity;
import com.example.presupuestariov2.data.local.ClientDao;
import com.example.presupuestariov2.data.local.ClientEntity;
import com.example.presupuestariov2.data.local.ReceivableEntity;
import com.example.presupuestariov2.data.local.UserEntity;
import com.example.presupuestariov2.data.modelos.Budget;
import com.example.presupuestariov2.data.modelos.BudgetItem;
import com.example.presupuestariov2.data.modelos.Client;
import com.example.presupuestariov2.data.modelos.Receivable;
import com.example.presupuestariov2.data.modelos.User;
import com.example.presupuestariov2.utils.AppExecutors;
import com.example.presupuestariov2.utils.FormatUtils;
import com.example.presupuestariov2.utils.HashUtils;
import com.example.presupuestariov2.utils.PreferencesManager;

import java.util.ArrayList;
import java.util.List;

// Repositorio (capa Modelo): único punto de acceso a los datos de Room. Es singleton
public class DataManager {

    private static final String TAG = "Repo_DataManager";
    private static volatile DataManager instance;

    private volatile AppDatabase db;
    private volatile boolean initialized = false;
    private volatile boolean seeded = false;

    private DataManager() {}

    // Singleton: siempre se usa la misma instancia
    public static DataManager getInstance() {
        if (instance == null) {
            synchronized (DataManager.class) {
                if (instance == null) {
                    instance = new DataManager();
                }
            }
        }
        return instance;
    }

    // Se inicializa la base con el Context de la aplicación
    public synchronized void init(Context context) {
        if (initialized) return;
        try {
            // build() no abre la base, es seguro en el hilo principal
            db = AppDatabase.getInstance(context);
            initialized = true;
            AppExecutors.getInstance().diskIO().execute(this::ensureSeeded);
            Log.d(TAG, "init ok");
        } catch (Exception e) {
            Log.e(TAG, "init error", e);
        }
    }

    public boolean isInitialized() { return initialized; }

    // Garantiza que el seed termine antes de cualquier lectura (siempre desde diskIO)
    private void ensureSeeded() {
        if (seeded) return;
        synchronized (this) {
            if (seeded) return;
            seedIfEmpty();
            seeded = true;
        }
    }

    // Clientes con su cantidad de presupuestos y total (se llama desde un hilo secundario)
    public List<Client> getClients() {
        ensureSeeded();
        try {
            List<ClientEntity> entities = db.clientDao().getAll();
            List<Client> out = new ArrayList<>();
            for (ClientEntity e : entities) {
                int budgetsCount = countBudgetsForClient(e.getId());
                double total = sumTotalsForClient(e.getId());
                String phone = e.getPhone() != null ? e.getPhone() : "";
                Client c = new Client(e.getName(), e.getEmail(), phone,
                        budgetsCount, 0, total);
                c.setDbId(e.getId());
                out.add(c);
            }
            return out;
        } catch (Exception e) {
            Log.e(TAG, "getClients", e);
            throw e;
        }
    }

    // Todos los presupuestos con sus ítems, pasados al modelo Budget
    public List<Budget> getBudgets() {
        ensureSeeded();
        try {
            List<BudgetDao.BudgetWithItems> rows = db.budgetDao().getBudgetsWithItems();
            List<ClientEntity> clients = db.clientDao().getAll();
            List<Budget> out = new ArrayList<>();
            for (BudgetDao.BudgetWithItems row : rows) {
                if (row == null || row.budget == null) continue;
                out.add(toBudget(row, resolveClientName(clients, row.budget.getClientId())));
            }
            return out;
        } catch (Exception e) {
            Log.e(TAG, "getBudgets", e);
            throw e;
        }
    }

    // Todos los cobros, pasados al modelo Receivable
    public List<Receivable> getReceivables() {
        ensureSeeded();
        try {
            List<ReceivableEntity> entities = db.receivableDao().getAll();
            List<ClientEntity> clients = db.clientDao().getAll();
            List<Receivable> out = new ArrayList<>();
            for (ReceivableEntity e : entities) {
                String clientName = resolveClientName(clients, e.getClientId());
                Receivable r;
                try {
                    r = new Receivable(clientName, e.getCode(), "Vence " + FormatUtils.dateText(e.getDueDate()),
                            e.getAmount(), Receivable.Status.valueOf(e.getStatus()));
                } catch (Exception ex) {
                    r = new Receivable(clientName, e.getCode(), "Vence " + FormatUtils.dateText(e.getDueDate()),
                            e.getAmount(), Receivable.Status.PENDIENTE);
                }
                r.setDbId(e.getId());
                r.setClientId(e.getClientId());
                r.setBudgetId(e.getBudgetId());
                out.add(r);
            }
            return out;
        } catch (Exception e) {
            Log.e(TAG, "getReceivables", e);
            throw e;
        }
    }

    // Guarda un cliente nuevo y devuelve su id
    public long addClient(Client c) {
        if (c == null) return -1;
        ClientEntity e = new ClientEntity();
        e.setName(c.getName());
        e.setEmail(c.getEmail());
        e.setPhone(c.getPhone() != null ? c.getPhone() : "");
        e.setCreatedAt(System.currentTimeMillis());
        try {
            long id = db.clientDao().insert(e);
            c.setDbId(id);
            Log.d(TAG, "addClient ok id=" + id);
            return id;
        } catch (Exception ex) {
            Log.e(TAG, "addClient error", ex);
            return -1;
        }
    }

    // Guarda un presupuesto con sus ítems y devuelve su id
    public long addBudget(Budget b) {
        if (b == null) return -1;
        long clientId = resolveClientIdByName(b.getClientName());
        if (clientId == -1) return -1;

        BudgetEntity be = new BudgetEntity();
        be.setCode(b.getId());
        be.setClientId(clientId);
        be.setDate(System.currentTimeMillis());
        be.setDescripcionServicio(b.getDescripcionServicio());
        be.setTotalAmount(b.getTotalAmount());
        be.setStatus(b.getStatus() != null ? b.getStatus().name() : Budget.Status.BORRADOR.name());
        be.setCreatedAt(System.currentTimeMillis());
        long budgetDbId;
        try {
            budgetDbId = db.budgetDao().insertBudget(be);
        } catch (Exception e) {
            Log.e(TAG, "addBudget insert", e);
            return -1;
        }
        b.setDbId(budgetDbId);
        b.setClientId(clientId);

        try {
            List<BudgetItemEntity> itemEntities = new ArrayList<>();
            for (BudgetItem it : b.getItems()) {
                BudgetItemEntity ie = new BudgetItemEntity();
                ie.setBudgetId(budgetDbId);
                ie.setDescripcion(it.getDescripcion());
                ie.setCantidad(it.getCantidad());
                ie.setUnidadMedida(it.getUnidadMedida());
                ie.setPrecioUnitario(it.getPrecioUnitario());
                itemEntities.add(ie);
            }
            if (!itemEntities.isEmpty()) {
                db.budgetDao().insertItems(itemEntities);
            }
        } catch (Exception e) {
            Log.e(TAG, "addBudget items", e);
        }

        ReceivableEntity re = new ReceivableEntity();
        re.setCode(be.getCode());
        re.setClientId(clientId);
        re.setBudgetId(budgetDbId);
        re.setAmount(be.getTotalAmount());
        re.setDueDate(PreferencesManager.getInstance().dueDateFromNow());
        re.setStatus(Receivable.Status.PENDIENTE.name());
        try {
            db.receivableDao().insert(re);
        } catch (Exception ignored) {
        }
        Log.d(TAG, "addBudget ok id=" + budgetDbId);
        return budgetDbId;
    }

    // Guarda un cobro nuevo
    public long addReceivable(Receivable r) {
        if (r == null) return -1;
        long clientId = resolveClientIdByName(r.getClientName());
        if (clientId == -1) return -1;
        BudgetEntity linked;
        try {
            linked = db.budgetDao().getByCode(r.getCode());
        } catch (Exception e) {
            Log.e(TAG, "addReceivable lookup", e);
            return -1;
        }
        long budgetId = linked != null ? linked.getId() : -1;
        if (budgetId == -1) return -1;

        ReceivableEntity e = new ReceivableEntity();
        e.setCode(r.getCode());
        e.setClientId(clientId);
        e.setBudgetId(budgetId);
        e.setAmount(r.getAmount());
        e.setDueDate(PreferencesManager.getInstance().dueDateFromNow());
        e.setStatus(r.getStatus() != null ? r.getStatus().name() : Receivable.Status.PENDIENTE.name());
        try {
            long id = db.receivableDao().insert(e);
            r.setDbId(id);
            r.setClientId(clientId);
            r.setBudgetId(budgetId);
            Log.d(TAG, "addReceivable ok id=" + id);
            return id;
        } catch (Exception ex) {
            Log.e(TAG, "addReceivable insert", ex);
            return -1;
        }
    }

    // Cambia el estado de un presupuesto en la base
    public void updateBudgetStatus(Budget b) {
        if (b == null || b.getDbId() == 0) return;
        try {
            db.budgetDao().updateStatus(b.getDbId(),
                    b.getStatus() != null ? b.getStatus().name() : Budget.Status.BORRADOR.name());
        } catch (Exception e) {
            Log.e(TAG, "updateBudgetStatus", e);
            throw e;
        }
    }

    // Cambia el estado de un cobro en la base
    public void updateReceivableStatus(Receivable r) {
        if (r == null || r.getDbId() == 0) return;
        try {
            db.receivableDao().updateStatus(r.getDbId(),
                    r.getStatus() != null ? r.getStatus().name() : Receivable.Status.PENDIENTE.name());
        } catch (Exception e) {
            Log.e(TAG, "updateReceivableStatus", e);
            throw e;
        }
    }

    // ===== Detalle, edición y borrado de presupuestos =====

    // Busca un presupuesto por id (para la pantalla de detalle)
    public Budget getBudget(long budgetDbId) {
        ensureSeeded();
        BudgetDao.BudgetWithItems row = db.budgetDao().getBudgetWithItems(budgetDbId);
        if (row == null || row.budget == null) return null;
        ClientEntity client = db.clientDao().getById(row.budget.getClientId());
        return toBudget(row, client != null ? client.getName() : "Desconocido");
    }

    // Presupuestos de un cliente (para su ficha)
    public List<Budget> getBudgetsForClient(long clientDbId) {
        List<Budget> out = new ArrayList<>();
        for (Budget b : getBudgets()) {
            if (b.getClientId() == clientDbId) out.add(b);
        }
        return out;
    }

    // Un presupuesto con su cobro PAGADO no se puede borrar ni cambiar de monto
    public boolean isBudgetPaid(long budgetDbId) {
        ReceivableEntity r = db.receivableDao().getByBudgetId(budgetDbId);
        return r != null && Receivable.Status.PAGADO.name().equals(r.getStatus());
    }

    // Reemplaza cliente, descripción, ítems y total; mantiene código, fecha y estado.
    // El cobro asociado se actualiza con el nuevo total y cliente.
    public boolean updateBudget(Budget b) {
        if (b == null || b.getDbId() == 0) return false;
        long clientId = resolveClientIdByName(b.getClientName());
        if (clientId == -1) return false;
        try {
            db.runInTransaction(() -> {
                BudgetEntity be = db.budgetDao().getById(b.getDbId());
                if (be == null) throw new IllegalStateException("Presupuesto inexistente");
                be.setClientId(clientId);
                be.setDescripcionServicio(b.getDescripcionServicio());
                be.setTotalAmount(b.getTotalAmount());
                db.budgetDao().updateBudget(be);

                db.budgetDao().deleteItemsForBudget(be.getId());
                List<BudgetItemEntity> itemEntities = new ArrayList<>();
                for (BudgetItem it : b.getItems()) {
                    BudgetItemEntity ie = new BudgetItemEntity();
                    ie.setBudgetId(be.getId());
                    ie.setDescripcion(it.getDescripcion());
                    ie.setCantidad(it.getCantidad());
                    ie.setUnidadMedida(it.getUnidadMedida());
                    ie.setPrecioUnitario(it.getPrecioUnitario());
                    itemEntities.add(ie);
                }
                if (!itemEntities.isEmpty()) db.budgetDao().insertItems(itemEntities);

                db.receivableDao().updateForBudget(be.getId(), clientId, be.getTotalAmount());
            });
            Log.i(TAG, "updateBudget ok id=" + b.getDbId());
            return true;
        } catch (Exception e) {
            Log.e(TAG, "updateBudget error", e);
            return false;
        }
    }

    // Borra un presupuesto y devuelve true si se borró
    public boolean deleteBudget(long budgetDbId) {
        try {
            int rows = db.budgetDao().deleteBudget(budgetDbId);
            Log.i(TAG, "deleteBudget id=" + budgetDbId + " rows=" + rows);
            return rows > 0;
        } catch (Exception e) {
            Log.e(TAG, "deleteBudget error", e);
            return false;
        }
    }

    // ===== Ficha de cliente =====

    // Busca un cliente por id
    public Client getClient(long clientDbId) {
        ensureSeeded();
        ClientEntity e = db.clientDao().getById(clientDbId);
        if (e == null) return null;
        Client c = new Client(e.getName(), e.getEmail(), e.getPhone() != null ? e.getPhone() : "",
                countBudgetsForClient(e.getId()), 0, sumTotalsForClient(e.getId()));
        c.setDbId(e.getId());
        return c;
    }

    // Busca un cliente por nombre
    public Client getClientByName(String name) {
        long id = resolveClientIdByName(name);
        return id != -1 ? getClient(id) : null;
    }

    // Convierte la fila de Room al modelo Budget que usa la vista
    private Budget toBudget(BudgetDao.BudgetWithItems row, String clientName) {
        List<BudgetItem> items = new ArrayList<>();
        if (row.items != null) {
            for (BudgetItemEntity ie : row.items) {
                items.add(new BudgetItem(ie.getDescripcion(), ie.getCantidad(),
                        ie.getUnidadMedida(), ie.getPrecioUnitario()));
            }
        }
        Budget.Status status;
        try {
            status = Budget.Status.valueOf(row.budget.getStatus());
        } catch (Exception ex) {
            status = Budget.Status.BORRADOR;
        }
        Budget b = new Budget(row.budget.getCode(), clientName,
                FormatUtils.dateText(row.budget.getDate()), row.budget.getTotalAmount(),
                status, row.budget.getDescripcionServicio(), items);
        b.setDbId(row.budget.getId());
        b.setClientId(row.budget.getClientId());
        return b;
    }

    // ===== Usuarios / sesión =====

    // Verifica si el email ya está registrado
    public boolean emailExists(String email) {
        if (email == null) return false;
        return db.userDao().getByEmail(email.trim()) != null;
    }

    // Registra un usuario guardando la contraseña hasheada (HashUtils)
    public long registerUser(String name, String email, String password) {
        if (name == null || email == null || password == null) return -1;
        UserEntity e = new UserEntity();
        e.setName(name.trim());
        e.setEmail(email.trim().toLowerCase());
        String salt = HashUtils.newSalt();
        e.setSalt(salt);
        e.setPasswordHash(HashUtils.hash(password, salt));
        e.setCreatedAt(System.currentTimeMillis());
        try {
            long id = db.userDao().insert(e);
            Log.i(TAG, "registerUser ok id=" + id);
            return id;
        } catch (Exception ex) {
            Log.e(TAG, "registerUser error", ex);
            return -1;
        }
    }

    // Devuelve el usuario si las credenciales son válidas, o null
    public User login(String email, String password) {
        if (email == null || password == null) return null;
        UserEntity e = db.userDao().getByEmail(email.trim());
        if (e == null || !HashUtils.matches(password, e.getSalt(), e.getPasswordHash())) {
            Log.d(TAG, "login rechazado");
            return null;
        }
        return toUser(e);
    }

    // Busca el usuario por id (el de la sesión)
    public User getUserById(long id) {
        if (id <= 0) return null;
        UserEntity e = db.userDao().getById(id);
        return e != null ? toUser(e) : null;
    }

    // Convierte la entidad de Room al modelo User
    private User toUser(UserEntity e) {
        User u = new User(e.getName(), e.getEmail());
        u.setDbId(e.getId());
        return u;
    }

    // Obtiene el id del cliente a partir del nombre
    private long resolveClientIdByName(String name) {
        if (name == null) return -1;
        try {
            ClientEntity e = db.clientDao().getByName(name);
            return e != null ? e.getId() : -1;
        } catch (Exception e) {
            Log.e(TAG, "resolveClient", e);
            return -1;
        }
    }

    // Obtiene el nombre del cliente a partir del id
    private String resolveClientName(List<ClientEntity> clients, long clientId) {
        try {
            for (ClientEntity c : clients) {
                if (c.getId() == clientId) return c.getName();
            }
        } catch (Exception e) {
            Log.e(TAG, "resolveClientName", e);
        }
        return "Desconocido";
    }

    // Cuenta los presupuestos de un cliente
    private int countBudgetsForClient(long clientId) {
        int count = 0;
        try {
            for (BudgetEntity b : db.budgetDao().getAllBudgets()) {
                if (b.getClientId() == clientId) count++;
            }
        } catch (Exception e) {
            Log.e(TAG, "countBudgets", e);
        }
        return count;
    }

    // Suma los totales de los presupuestos de un cliente
    private double sumTotalsForClient(long clientId) {
        double total = 0;
        try {
            for (BudgetEntity b : db.budgetDao().getAllBudgets()) {
                if (b.getClientId() == clientId) total += b.getTotalAmount();
            }
        } catch (Exception e) {
            Log.e(TAG, "sumTotals", e);
        }
        return total;
    }

    // Carga datos de ejemplo si la base está vacía
    private void seedIfEmpty() {
        try {
            ClientDao clientDao = db.clientDao();
            if (clientDao.count() > 0) return;

            ClientEntity pedro = new ClientEntity();
            pedro.setName("Pedro García");
            pedro.setEmail("pedro@email.com");
            pedro.setPhone("");
            pedro.setCreatedAt(System.currentTimeMillis());
            long pedroId = clientDao.insert(pedro);

            ClientEntity maria = new ClientEntity();
            maria.setName("María López");
            maria.setEmail("maria@email.com");
            maria.setPhone("");
            maria.setCreatedAt(System.currentTimeMillis());
            clientDao.insert(maria);

            BudgetEntity budget = new BudgetEntity();
            budget.setCode("#00125");
            budget.setClientId(pedroId);
            budget.setDate(System.currentTimeMillis());
            budget.setDescripcionServicio("Presupuesto inicial de ejemplo");
            budget.setTotalAmount(450000);
            budget.setStatus(Budget.Status.APROBADO.name());
            budget.setCreatedAt(System.currentTimeMillis());
            long budgetId = db.budgetDao().insertBudget(budget);

            BudgetItemEntity item = new BudgetItemEntity();
            item.setBudgetId(budgetId);
            item.setDescripcion("Servicio inicial");
            item.setCantidad(1);
            item.setUnidadMedida("global");
            item.setPrecioUnitario(450000);
            List<BudgetItemEntity> items = new ArrayList<>();
            items.add(item);
            db.budgetDao().insertItems(items);

            ReceivableEntity receivable = new ReceivableEntity();
            receivable.setCode("#00125");
            receivable.setClientId(pedroId);
            receivable.setBudgetId(budgetId);
            receivable.setAmount(450000);
            receivable.setDueDate(PreferencesManager.getInstance().dueDateFromNow());
            receivable.setStatus(Receivable.Status.PENDIENTE.name());
            try {
                db.receivableDao().insert(receivable);
            } catch (Exception ignored) {}
            Log.d(TAG, "seed ok");
        } catch (Exception e) {
            Log.e(TAG, "seed", e);
        }
    }
}
