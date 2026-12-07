import com.xiaotang.listeners.JiangluoPlayerListener;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

public final class ChestplateRestoreTest {
    private static final class InventoryState {
        private ItemStack chestplate;
        private ItemStack[] contents = new ItemStack[36];
        private final ArrayList<ItemStack> added = new ArrayList<ItemStack>();
    }

    private static final class TestItemStack extends ItemStack {
        private final Material material;
        private final boolean temporary;

        private TestItemStack(Material material, boolean temporary) {
            super(material);
            this.material = material;
            this.temporary = temporary;
        }

        @Override
        public Material getType() {
            return this.material;
        }

        @Override
        public boolean hasItemMeta() {
            return this.temporary;
        }

        @Override
        public ItemMeta getItemMeta() {
            return (ItemMeta)Proxy.newProxyInstance(ItemMeta.class.getClassLoader(), new Class<?>[]{ItemMeta.class}, (proxy, method, args) -> {
                if (method.getName().equals("hasLore")) {
                    return true;
                }
                if (method.getName().equals("getLore")) {
                    return Arrays.asList("\u00a77\u843d\u5730\u6d88\u5931", "\u00a77\u65e0\u6389\u843d\u4f24\u5bb3");
                }
                return defaultValue(method.getReturnType());
            });
        }

        @Override
        public TestItemStack clone() {
            return this;
        }
    }

    public static void main(String[] args) throws Exception {
        JiangluoPlayerListener listener = allocateListener();
        Method restore = JiangluoPlayerListener.class.getDeclaredMethod("restoreReplacedChestplate", Player.class);
        restore.setAccessible(true);
        Field replacementsField = JiangluoPlayerListener.class.getDeclaredField("replacedChestplates");
        replacementsField.setAccessible(true);
        Map<UUID, ItemStack> replacements = new HashMap<UUID, ItemStack>();
        replacementsField.set(listener, replacements);

        UUID playerId = UUID.randomUUID();
        TestItemStack armor = new TestItemStack(Material.DIAMOND_CHESTPLATE, false);
        TestItemStack temporaryElytra = new TestItemStack(Material.ELYTRA, true);
        InventoryState normalLanding = new InventoryState();
        normalLanding.chestplate = temporaryElytra;
        replacements.put(playerId, armor);
        restore.invoke(listener, player(playerId, normalLanding));
        check(normalLanding.chestplate == armor, "landing must restore the replaced chestplate");
        check(!replacements.containsKey(playerId), "restored chestplate state must be cleared");

        InventoryState manuallyChanged = new InventoryState();
        manuallyChanged.chestplate = new TestItemStack(Material.IRON_CHESTPLATE, false);
        manuallyChanged.contents[4] = temporaryElytra;
        replacements.put(playerId, armor);
        restore.invoke(listener, player(playerId, manuallyChanged));
        check(manuallyChanged.chestplate.getType() == Material.IRON_CHESTPLATE, "a manually equipped chestplate must not be overwritten");
        check(manuallyChanged.contents[4] == null, "the temporary elytra must be removed from inventory");
        check(manuallyChanged.added.size() == 1 && manuallyChanged.added.get(0) == armor, "the replaced chestplate must return to inventory");

        InventoryState emptyBeforeFlight = new InventoryState();
        emptyBeforeFlight.chestplate = temporaryElytra;
        replacements.put(playerId, null);
        restore.invoke(listener, player(playerId, emptyBeforeFlight));
        check(emptyBeforeFlight.chestplate == null, "an originally empty chest slot must be restored as empty");
        System.out.println("Chestplate restore tests passed");
    }

    private static JiangluoPlayerListener allocateListener() throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field field = unsafeClass.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Object unsafe = field.get(null);
        return (JiangluoPlayerListener)unsafeClass.getMethod("allocateInstance", Class.class).invoke(unsafe, JiangluoPlayerListener.class);
    }

    private static Player player(UUID playerId, InventoryState state) {
        PlayerInventory inventory = (PlayerInventory)Proxy.newProxyInstance(PlayerInventory.class.getClassLoader(), new Class<?>[]{PlayerInventory.class}, (proxy, method, args) -> {
            if (method.getName().equals("getChestplate")) {
                return state.chestplate;
            }
            if (method.getName().equals("setChestplate")) {
                state.chestplate = (ItemStack)args[0];
                return null;
            }
            if (method.getName().equals("getContents")) {
                return state.contents;
            }
            if (method.getName().equals("setItem")) {
                state.contents[(Integer)args[0]] = (ItemStack)args[1];
                return null;
            }
            if (method.getName().equals("addItem")) {
                state.added.addAll(Arrays.asList((ItemStack[])args[0]));
                return new HashMap<Integer, ItemStack>();
            }
            return defaultValue(method.getReturnType());
        });
        return (Player)Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (proxy, method, args) -> {
            if (method.getName().equals("getUniqueId")) {
                return playerId;
            }
            if (method.getName().equals("getInventory")) {
                return inventory;
            }
            return defaultValue(method.getReturnType());
        });
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == char.class) {
            return '\0';
        }
        return 0;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
