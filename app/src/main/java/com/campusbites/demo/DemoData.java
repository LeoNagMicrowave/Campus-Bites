package com.campusbites.demo;

import com.campusbites.model.*;
import com.campusbites.service.MarketplaceService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;

/**
 * Builds a demo marketplace in its own data folder: an admin, a buyer, five student sellers,
 * eight listings, orders in every stage, and a few conversations. Classroom demos only.
 *
 * Usage: DemoData <empty data folder> [assets folder]
 * The assets folder may hold "food" and "users" subfolders (or the photos directly):
 *   food:  bento, bread, cookies, or a listing's name such as chicken-adobo-rice.jpg
 *   users: cat1..cat4 (given to Shan, Bea, Ria and Carlo), or a first name such as bea.jpg
 * Run it with: ./gradlew :app:seedDemo   (see README section "Demo data")
 */
public final class DemoData {
    private static final char[] PASSWORD = "password123".toCharArray();
    private static final String DOMAIN = "ciit.edu.ph";

    private record Item(String seller, String name, String description, long price, int stock, String category, String spot, String photo) {}

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args.length > 0 ? args[0] : System.getProperty("user.home") + "/campus-bites-demo");
        Path assets = args.length > 1 && !args[1].isBlank() ? Path.of(args[1]) : null;
        Path photos = assets == null ? null : Files.isDirectory(assets.resolve("food")) ? assets.resolve("food") : assets;
        Path faces = assets == null ? null : Files.isDirectory(assets.resolve("users")) ? assets.resolve("users") : assets;
        if (Files.exists(dir.resolve("campusbites.db"))) {
            System.err.println("A marketplace already exists in " + dir + ".");
            System.err.println("Delete that folder (or pass -PdataDir=<another empty folder>) and run this again.");
            System.exit(1);
        }
        Files.createDirectories(dir);
        MarketplaceService s = new MarketplaceService(dir, DOMAIN);

        s.setupAdmin("Campus Admin", "admin", "admin@" + DOMAIN, PASSWORD); s.logout();
        User shan = register(s, "Shan Reyes", "2024-00100", "shan");
        Map<String, User> sellers = new LinkedHashMap<>();
        String[][] people = {
            {"Bea Mendoza", "2024-00101", "bea", "Bea's Kitchen", "Meals,Desserts", "Home-cooked ulam and leche flan from my lola's recipe."},
            {"Ria Perez", "2024-00102", "ria", "Ria's Brews", "Drinks", "Iced coffee and fresh juices between classes."},
            {"Carlo Dizon", "2024-00103", "carlo", "Carlo's Siomai", "Snacks,Meals", "Steamed siomai and pancit, made every morning."},
            {"Mika Santos", "2024-00104", "mika", "Mika's Merienda", "Snacks,Desserts", "Turon, banana cue and other merienda."},
        };
        for (String[] p : people) {
            User u = register(s, p[0], p[1], p[2]);
            s.login(u.email(), PASSWORD);
            s.submitApplication(u.id(), new ApplicationDraft(p[3], p[5], List.of(p[4].split(",")), true));
            s.logout();
            sellers.put(p[2], u);
        }
        // Two more students waiting for review, so the admin's Seller applications screen has work to do.
        for (String[] p : new String[][]{
                {"Andrea Lim", "2024-00116", "andrea", "Andrea's Bakes", "Desserts,Snacks", "I bake ensaymada and ube crinkles on weekends and can bring a tray every Monday and Wednesday."},
                {"Kenji Tan", "2024-00117", "kenji", "Kenji's Musubi", "Meals,Snacks", "I make spam musubi every morning and classmates keep asking to buy some. I can sell before first period and at lunch."}}) {
            User u = register(s, p[0], p[1], p[2]);
            s.login(u.email(), PASSWORD);
            s.submitApplication(u.id(), new ApplicationDraft(p[3], p[5], List.of(p[4].split(",")), true));
            s.logout();
        }
        User josh = register(s, "Josh Ramos", "2024-00105", "josh");
        s.login(josh.email(), PASSWORD);
        s.submitApplication(josh.id(), new ApplicationDraft("Josh's Pancit", "Family pancit recipe, cooked fresh for lunch.", List.of("Meals"), true));
        s.logout();
        User admin = s.login("admin", PASSWORD);
        for (SellerApplication a : s.applications(admin.id(), null))
            if (!a.shopName().startsWith("Josh") && !a.shopName().startsWith("Andrea") && !a.shopName().startsWith("Kenji")) s.reviewApplication(admin.id(), a.id(), true, "Welcome to Campus Bites!");
        s.logout();

        // Pictures for some students; the rest show their initials.
        Map<String, User> everyone = new LinkedHashMap<>();
        everyone.put("shan", shan); everyone.putAll(sellers); everyone.put("josh", josh);
        String[][] cats = {{"shan", "cat1"}, {"bea", "cat2"}, {"ria", "cat3"}, {"carlo", "cat4"}};
        int withFaces = 0;
        for (var entry : everyone.entrySet()) {
            String fallback = null;
            for (String[] c : cats) if (c[0].equals(entry.getKey())) fallback = c[1];
            Path face = find(faces, entry.getKey() + (fallback == null ? "" : "|" + fallback));
            if (face == null) continue;
            Path target = dir.resolve("avatars"); Files.createDirectories(target);
            String name = face.getFileName().toString().toLowerCase(Locale.ROOT);
            Files.copy(face, target.resolve(entry.getValue().id() + (name.endsWith(".png") ? ".png" : ".jpg")), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            withFaces++;
        }

        List<Item> items = List.of(
            new Item("bea", "Chicken Adobo Rice", "Soy-vinegar braised chicken over garlic rice, with a soft egg.", 7500, 12, "Meals", "Main Lobby", "chicken-adobo-rice"),
            new Item("carlo", "Pancit Canton", "Stir-fried noodles with cabbage, carrots and pork.", 4500, 8, "Meals", "Canteen Area", "pancit-canton"),
            new Item("carlo", "Pork Siomai, 4 pcs", "Steamed pork dumplings with chili garlic and calamansi.", 3500, 15, "Snacks", "Library Entrance", "pork-siomai"),
            new Item("mika", "Turon, 3 pcs", "Banana and langka spring rolls with caramelized sugar.", 3000, 3, "Snacks", "Main Lobby", "turon"),
            new Item("mika", "Banana Cue", "Caramelized saba on a stick.", 2000, 9, "Snacks", "Main Lobby", "banana-cue"),
            new Item("ria", "Iced Spanish Latte", "Espresso, milk and condensed milk over ice.", 6500, 10, "Drinks", "Library Entrance", "iced-spanish-latte"),
            new Item("ria", "Calamansi Juice", "Fresh calamansi with honey, served cold.", 2500, 20, "Drinks", "Library Entrance", "calamansi-juice"),
            new Item("bea", "Leche Flan", "Silky caramel custard in a 4 oz cup.", 4000, 6, "Desserts", "Main Lobby", "leche-flan"),
            new Item("bea", "Chicken Bento", "Rice, fried chicken, egg and pickled veggies in one box.", 9500, 7, "Meals", "Canteen Area", "chicken-bento|bento"),
            new Item("mika", "Pandesal, 10 pcs", "Soft bread rolls, baked this morning.", 5000, 12, "Snacks", "Main Lobby", "pandesal|bread"),
            new Item("mika", "Choco Chip Cookies, 6 pcs", "Chewy cookies with dark chocolate chips.", 6000, 2, "Desserts", "Library Entrance", "choco-chip-cookies|cookies"));
        Map<String, Long> ids = new HashMap<>();
        int withPhotos = 0;
        for (Item it : items) {
            User seller = sellers.get(it.seller());
            s.login(seller.email(), PASSWORD);
            String image = photo(s, photos, it.photo());
            if (image != null) withPhotos++;
            Product p = s.saveProduct(seller.id(), new ProductDraft(it.name(), it.description(), it.price(), it.stock(), it.category(), image, List.of(it.spot())), null);
            ids.put(it.name(), p.id());
            s.logout();
        }

        // The admin hides one listing, so Food listings and Activity logs show a moderation example.
        User moderator = s.login("admin", PASSWORD);
        s.hideProduct(moderator.id(), ids.get("Banana Cue"), "Please add a real photo of your banana cue before it goes back on Browse food.");
        s.logout();

        String today = LocalDate.now().toString(), tomorrow = LocalDate.now().plusDays(1).toString();
        // Shan's orders: one picked up, one cancelled, one ready, two waiting.
        s.login(shan.email(), PASSWORD);
        Order turon = s.placeOrder(shan.id(), ids.get("Turon, 3 pcs"), 1, "Main Lobby");
        Order flanOld = s.placeOrder(shan.id(), ids.get("Leche Flan"), 1, "Main Lobby");
        s.transition(shan.id(), flanOld.id(), OrderStatus.CANCELLED, null);
        Order siomai = s.placeOrder(shan.id(), ids.get("Pork Siomai, 4 pcs"), 2, "Library Entrance");
        Order latte = s.placeOrder(shan.id(), ids.get("Iced Spanish Latte"), 1, "Library Entrance");
        s.placeOrder(shan.id(), ids.get("Chicken Adobo Rice"), 2, "Main Lobby");
        s.placeOrder(shan.id(), ids.get("Leche Flan"), 1, "Main Lobby");
        s.sendMessage(shan.id(), sellers.get("bea").id(), ids.get("Chicken Adobo Rice"), "Hi! Can I get the adobo at 12 by the lobby?");
        s.logout();
        // Josh (not a seller yet) also buys, so sellers have more than one customer.
        s.login(josh.email(), PASSWORD);
        Order joshLatte = s.placeOrder(josh.id(), ids.get("Calamansi Juice"), 2, "Library Entrance");
        s.placeOrder(josh.id(), ids.get("Pancit Canton"), 1, "Canteen Area");
        s.logout();

        complete(s, sellers.get("carlo"), siomai, today + " 12:00");
        complete(s, sellers.get("mika"), turon, today + " 10:00");
        s.login("bea@" + DOMAIN, PASSWORD);
        s.sendMessage(sellers.get("bea").id(), shan.id(), ids.get("Chicken Adobo Rice"), "Got it, see you at the lobby at 12");
        s.logout();
        s.login("carlo@" + DOMAIN, PASSWORD);
        s.sendMessage(sellers.get("carlo").id(), shan.id(), ids.get("Pork Siomai, 4 pcs"), "Thanks too, the siomai was great");
        s.logout();
        User ria = sellers.get("ria");
        s.login(ria.email(), PASSWORD);
        s.sendMessage(ria.id(), shan.id(), ids.get("Iced Spanish Latte"), "Hi, your iced latte is next in line");
        s.transition(ria.id(), latte.id(), OrderStatus.ACCEPTED, tomorrow + " 10:30");
        s.transition(ria.id(), latte.id(), OrderStatus.PREPARING, null);
        s.transition(ria.id(), joshLatte.id(), OrderStatus.ACCEPTED, tomorrow + " 13:00");
        s.logout();
        s.login(shan.email(), PASSWORD);
        s.sendMessage(shan.id(), ria.id(), ids.get("Iced Spanish Latte"), "Thanks! Can I get it at 10:30 by the library?");
        s.logout();
        s.login(ria.email(), PASSWORD);
        s.transition(ria.id(), latte.id(), OrderStatus.READY_FOR_PICKUP, tomorrow + " 10:30");
        s.sendMessage(ria.id(), shan.id(), ids.get("Iced Spanish Latte"), "It's ready. I'm at the library entrance with a blue tote bag");
        s.logout();

        System.out.println();
        System.out.println("Demo marketplace created in " + dir);
        System.out.println("Listings with photos: " + withPhotos + " of " + items.size()
                + (photos == null ? " (no assets folder given)" : " (from " + photos + ")"));
        System.out.println("Students with pictures: " + withFaces + " of " + everyone.size()
                + (faces == null ? "" : " (from " + faces + ")"));
        System.out.println();
        System.out.println("Every account's password is: password123");
        System.out.println("  admin                 Administrator (Josh's seller application is waiting for you)");
        System.out.println("  shan@" + DOMAIN + "     Buyer with orders, history and messages");
        System.out.println("  ria@" + DOMAIN + "      Seller: drinks, has incoming orders");
        System.out.println("  bea@" + DOMAIN + "      Seller: meals and desserts");
        System.out.println("  carlo@" + DOMAIN + "    Seller: siomai and pancit");
        System.out.println("  mika@" + DOMAIN + "     Seller: merienda");
        System.out.println("  josh@" + DOMAIN + "     Buyer whose seller application is pending");
        System.out.println();
        System.out.println("Open it with:  ./gradlew :app:run -PdataDir=" + dir + " --console=plain");
    }

    private static User register(MarketplaceService s, String name, String id, String handle) {
        User u = s.register(name, id, handle + "@" + DOMAIN, PASSWORD); s.logout(); return u;
    }

    private static void complete(MarketplaceService s, User seller, Order order, String time) {
        s.login(seller.email(), PASSWORD);
        s.transition(seller.id(), order.id(), OrderStatus.ACCEPTED, time);
        s.transition(seller.id(), order.id(), OrderStatus.PREPARING, null);
        s.transition(seller.id(), order.id(), OrderStatus.READY_FOR_PICKUP, time);
        s.transition(seller.id(), order.id(), OrderStatus.COMPLETED, null);
        s.logout();
    }

    /** Copies the first matching photo into the app's managed storage. */
    private static String photo(MarketplaceService s, Path folder, String names) {
        Path match = find(folder, names);
        if (match == null) return null;
        try { return s.importImage(match); }
        catch (Exception unreadable) { System.err.println("Skipped photo " + match + ": " + unreadable.getMessage()); return null; }
    }

    /** First file in the folder named one of names ("a|b"), as .jpg, .jpeg or .png in any case. */
    private static Path find(Path folder, String names) {
        if (folder == null || !Files.isDirectory(folder)) return null;
        for (String name : names.split("\\|")) {
            try (var files = Files.list(folder)) {
                Optional<Path> match = files.filter(f -> f.getFileName().toString().toLowerCase(Locale.ROOT)
                        .matches(java.util.regex.Pattern.quote(name) + "\\.(jpe?g|png)")).findFirst();
                if (match.isPresent()) return match.get();
            } catch (Exception unreadable) { return null; }
        }
        return null;
    }

    private DemoData() {}
}
