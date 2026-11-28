package co.superandes;

import co.superandes.ai.domain.AgentLog;
import co.superandes.ai.domain.ChatLog;
import co.superandes.crm.domain.Customer;
import co.superandes.pos.domain.Branch;
import co.superandes.pos.domain.Sale;
import co.superandes.pos.domain.SaleItem;
import co.superandes.scm.domain.Inventory;
import co.superandes.scm.domain.InventoryAdjustment;
import co.superandes.scm.domain.Product;
import co.superandes.scm.domain.PurchaseOrder;
import co.superandes.scm.domain.PurchaseOrderItem;
import co.superandes.scm.domain.PurchaseOrderStatus;
import co.superandes.scm.domain.Supplier;
import co.superandes.shared.domain.Role;
import co.superandes.shared.domain.RoleName;
import co.superandes.shared.domain.User;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainModelMappingTest {

    private static final List<Class<?>> ALL_ENTITIES = List.of(
            Role.class,
            User.class,
            Branch.class,
            Sale.class,
            SaleItem.class,
            Supplier.class,
            Product.class,
            Inventory.class,
            InventoryAdjustment.class,
            PurchaseOrder.class,
            PurchaseOrderItem.class,
            Customer.class,
            AgentLog.class,
            ChatLog.class
    );

    @Test
    void allEntitiesHaveJpaAnnotationsAndNoArgConstructor() {
        for (Class<?> entityClass : ALL_ENTITIES) {
            assertTrue(entityClass.isAnnotationPresent(Entity.class),
                    () -> entityClass.getSimpleName() + " debe tener @Entity");
            Table table = entityClass.getAnnotation(Table.class);
            assertTrue(table != null && !table.name().isBlank(),
                    () -> entityClass.getSimpleName() + " debe declarar @Table(name = ...)");
            assertDoesNotThrow(() -> {
                Constructor<?> ctor = entityClass.getDeclaredConstructor();
                ctor.setAccessible(true);
            }, () -> entityClass.getSimpleName() + " debe tener constructor sin argumentos");
        }
    }

    @Test
    void noEntityUsesFloatingPointTypes() {
        for (Class<?> entityClass : ALL_ENTITIES) {
            for (Field field : entityClass.getDeclaredFields()) {
                Class<?> type = field.getType();
                assertNotEquals(double.class, type, entityClass.getSimpleName() + "." + field.getName());
                assertNotEquals(Double.class, type, entityClass.getSimpleName() + "." + field.getName());
                assertNotEquals(float.class, type, entityClass.getSimpleName() + "." + field.getName());
                assertNotEquals(Float.class, type, entityClass.getSimpleName() + "." + field.getName());
            }
        }
    }

    @Test
    void entitiesDoNotReferenceEntitiesFromOtherModules() {
        for (Class<?> entityClass : ALL_ENTITIES) {
            String module = moduleOf(entityClass);
            for (Field field : entityClass.getDeclaredFields()) {
                checkSameModuleIfEntity(entityClass, module, field.getType());
                if (field.getGenericType() instanceof ParameterizedType pt) {
                    for (Type arg : pt.getActualTypeArguments()) {
                        if (arg instanceof Class<?> argClass) {
                            checkSameModuleIfEntity(entityClass, module, argClass);
                        }
                    }
                }
            }
        }
    }

    @Test
    void userRoleManagementAndDefaultsBehaveAsExpected() {
        Role admin = new Role(RoleName.ADMIN);
        Role adminDuplicate = new Role(RoleName.ADMIN);
        assertEquals(admin, adminDuplicate);

        User user = new User("admin@superandes.co", "$2a$10$hash");
        user.addRole(admin);
        user.addRole(adminDuplicate);
        assertEquals(1, user.getRoles().size());

        user.removeRole(admin);
        assertTrue(user.getRoles().isEmpty());
    }

    @Test
    void aggregateHelpersLinkChildrenAndSetDefaults() {
        Supplier supplier = new Supplier("Distribuidora Andes", "contacto@andes.co");
        assertTrue(supplier.getActive());

        Product product = new Product("Arroz 1kg", "Granos", new BigDecimal("2500.00"), new BigDecimal("3500.00"), 10, supplier);
        assertTrue(product.getActive());

        PurchaseOrder order = new PurchaseOrder(supplier, 1L, 1L, LocalDate.now().plusDays(3));
        assertEquals(PurchaseOrderStatus.PENDIENTE, order.getStatus());
        PurchaseOrderItem orderItem = new PurchaseOrderItem(product, 20);
        order.addItem(orderItem);
        assertSame(order, orderItem.getPurchaseOrder());
        assertEquals(1, order.getItems().size());

        Branch branch = new Branch("Sede Centro", "Bogotá");
        Sale sale = new Sale(branch, null, 1L, null, new BigDecimal("7000.00"));
        SaleItem saleItem = new SaleItem(1L, 2, new BigDecimal("3500.00"), new BigDecimal("2500.00"));
        sale.addItem(saleItem);
        assertSame(sale, saleItem.getSale());
        assertFalse(sale.getItems().isEmpty());
    }

    private static void checkSameModuleIfEntity(Class<?> owner, String ownerModule, Class<?> target) {
        if (target.isAnnotationPresent(Entity.class)) {
            assertEquals(ownerModule, moduleOf(target),
                    () -> owner.getName() + " no debe referenciar la entidad de otro módulo " + target.getName());
        }
    }

    private static String moduleOf(Class<?> clazz) {
        // co.superandes.<module>.domain.<Class>
        String[] parts = clazz.getPackageName().split("\\.");
        return parts[2];
    }
}
