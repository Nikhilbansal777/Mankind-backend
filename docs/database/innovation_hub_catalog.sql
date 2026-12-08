-- Matrix AI Innovation Hub catalog (from Matrix_AI_Innovation_Catalog_3217.pdf)
-- Idempotent upsert: categories, products, images, specs, inventory

-- Categories
INSERT INTO `category` (`id`, `created_at`, `description`, `name`, `updated_at`, `parent_id`)
VALUES
  (7, '2026-12-03 22:19:07', 'Food-waste and cooking products for the home', 'Home & Kitchen', '2026-12-03 22:19:07', NULL),
  (8, '2026-12-03 22:19:07', 'Humanoid, quadruped, and autonomous yard robots', 'Robotics', '2026-12-03 22:19:07', NULL),
  (9, '2026-12-03 22:19:07', 'Automated indoor growing and bird-recognition products', 'Smart Garden', '2026-12-03 22:19:07', NULL),
  (10, '2026-12-03 22:19:07', 'Mobile monitoring and automated home-cleaning robots', 'Smart Home Robots', '2026-12-03 22:19:07', NULL),
  (11, '2026-12-03 22:19:07', 'Wearable translation and recording assistants', 'AI Wearables', '2026-12-03 22:19:07', NULL)
ON DUPLICATE KEY UPDATE
  `description` = VALUES(`description`),
  `name` = VALUES(`name`),
  `updated_at` = VALUES(`updated_at`);

-- Products
INSERT INTO `products` (`id`, `brand`, `category_id`, `created_at`, `description`, `is_active`, `is_featured`, `model`, `name`, `sku`, `updated_at`, `average_rating`)
VALUES
  (70, 'Mill', 7, '2026-12-03 22:19:07', 'Dries and grinds food scraps into grounds; not finished compost.', 1, 1, 'Essential', 'Mill Essential', 'MATRIX-MILL-ESSENTIAL-001', NOW(6), NULL),
  (71, 'Unitree', 8, '2026-12-03 22:19:07', 'Lightweight programmable humanoid for mobility and robotics experiments.', 1, 1, 'R1', 'Unitree R1', 'MATRIX-UNITREE-R1-002', NOW(6), NULL),
  (72, 'Unitree', 8, '2026-12-03 22:19:07', 'Four-legged robotic platform with LiDAR and advanced motion control.', 1, 1, 'Go2', 'Unitree Go2', 'MATRIX-UNITREE-GO2-003', NOW(6), NULL),
  (73, 'Yarbo', 8, '2026-12-03 22:19:07', 'Modular platform for mowing, snow removal and leaf clearing.', 1, 0, 'Y40 All-Season Pro', 'Yarbo Y40 All-Season Pro', 'MATRIX-YARBO-Y40-004', NOW(6), NULL),
  (74, 'Plantaform', 9, '2026-12-03 22:19:07', 'Grows herbs and greens with nutrient fog and automated lighting.', 1, 0, 'V2', 'Plantaform V2', 'MATRIX-PLANTAFORM-V2-005', NOW(6), NULL),
  (75, 'Enabot', 10, '2026-12-03 22:19:07', 'Mobile home monitoring and remote communication via a camera-equipped robot.', 1, 0, 'EBO X', 'Enabot EBO X', 'MATRIX-ENABOT-EBO-X-006', NOW(6), NULL),
  (76, 'Timekettle', 11, '2026-12-03 22:19:07', 'Near-real-time speech translation for multilingual conversations.', 1, 1, 'W4 Pro', 'Timekettle W4 Pro', 'MATRIX-TIMEKETTLE-W4-PRO-007', NOW(6), NULL),
  (77, 'PLAUD', 11, '2026-12-03 22:19:07', 'Transcribes authorized recordings and produces summaries and action items.', 1, 0, 'NotePin S', 'PLAUD NotePin S', 'MATRIX-PLAUD-NOTEPIN-S-008', NOW(6), NULL),
  (78, 'Bird Buddy', 9, '2026-12-03 22:19:07', 'Camera captures visiting birds and AI identifies species.', 1, 1, 'Home', 'Bird Buddy Home', 'MATRIX-BIRD-BUDDY-HOME-009', NOW(6), NULL),
  (79, 'ECOVACS', 10, '2026-12-03 22:19:07', 'Uses suction and automated cleaning paths to clean glass surfaces.', 1, 0, 'WINBOT W2 PRO OMNI', 'ECOVACS WINBOT W2 PRO OMNI', 'MATRIX-ECOVACS-WINBOT-W2-010', NOW(6), NULL),
  (80, 'Brisk It', 7, '2026-12-03 22:19:07', 'Connected pellet grill with intelligent cooking guidance and temperature control.', 1, 0, 'Zelos-450', 'Brisk It Zelos-450', 'MATRIX-BRISKIT-ZELOS-450-011', NOW(6), NULL),
  (81, 'Roborock', 10, '2026-12-03 22:19:07', 'Uses a mechanical arm to move certain small objects while cleaning.', 1, 1, 'Saros Z70', 'Roborock Saros Z70', 'MATRIX-ROBOROCK-SAROS-Z70-012', NOW(6), NULL)
ON DUPLICATE KEY UPDATE
  `brand` = VALUES(`brand`),
  `category_id` = VALUES(`category_id`),
  `description` = VALUES(`description`),
  `is_active` = 1,
  `is_featured` = VALUES(`is_featured`),
  `model` = VALUES(`model`),
  `name` = VALUES(`name`),
  `sku` = VALUES(`sku`),
  `updated_at` = NOW(6);

-- Replace images for Innovation Hub products
DELETE FROM `product_images` WHERE `product_id` BETWEEN 70 AND 81;

INSERT INTO `product_images` (`product_id`, `image_url`, `images_order`) VALUES
  -- Mill Essential
  (70, 'https://images.unsplash.com/photo-1556911220-bff31c812dba?w=800', 0),
  (70, 'https://images.unsplash.com/photo-1556909114-f6e7ad7d3136?w=800', 1),
  -- Unitree R1
  (71, 'https://www.unitree.com/images/c5b186159f71449582895664c5983c0d_576x476.png', 0),
  (71, 'https://images.unsplash.com/photo-1485827404703-89b55fcc595e?w=800', 1),
  -- Unitree Go2
  (72, 'https://www.unitree.com/images/dbe1ad7978234edbbdc81bed9850c0f8_288x238.png', 0),
  (72, 'https://images.unsplash.com/photo-1581092160562-40aa08e78837?w=800', 1),
  -- Yarbo Y40
  (73, 'https://images.unsplash.com/photo-1558618666-fcd25c85cd64?w=800', 0),
  (73, 'https://images.unsplash.com/photo-1416879595882-3373a0480b5b?w=800', 1),
  -- Plantaform V2
  (74, 'https://images.unsplash.com/photo-1416879595882-3373a0480b5b?w=800', 0),
  (74, 'https://images.unsplash.com/photo-1466978913421-dad2ebd01d17?w=800', 1),
  -- Enabot EBO X
  (75, 'https://images.unsplash.com/photo-1563207153-f403bf289096?w=800', 0),
  (75, 'https://images.unsplash.com/photo-1581092918056-0c4c3acd3789?w=800', 1),
  -- Timekettle W4 Pro
  (76, 'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?w=800', 0),
  (76, 'https://images.unsplash.com/photo-1484704849700-f032a568e944?w=800', 1),
  -- PLAUD NotePin S
  (77, 'https://images.unsplash.com/photo-1434493789847-2f02dc6ca35d?w=800', 0),
  (77, 'https://images.unsplash.com/photo-1523275335684-37898b6baf30?w=800', 1),
  -- Bird Buddy Home
  (78, 'https://mybirdbuddy.eu/wp-content/uploads/2026/08/260128_Storefront_BB2_GiftWrapRed_3000x2560_MO_V1-1.webp', 0),
  (78, 'https://store.mybirdbuddy.com/wp-content/uploads/2023/04/Bird_Buddy_lifestyle_image_7.jpeg', 1),
  -- ECOVACS WINBOT
  (79, 'https://images.unsplash.com/photo-1558317374-067fb5f30001?w=800', 0),
  (79, 'https://images.unsplash.com/photo-1581578731548-c64695cc6952?w=800', 1),
  -- Brisk It Zelos-450
  (80, 'https://images.unsplash.com/photo-1544025162-d76694265947?w=800', 0),
  (80, 'https://images.unsplash.com/photo-1504674900247-0877df9cc836?w=800', 1),
  -- Roborock Saros Z70
  (81, 'https://images.unsplash.com/photo-1558317374-067fb5f30001?w=800', 0),
  (81, 'https://images.unsplash.com/photo-1581578731548-c64695cc6952?w=800', 1);

-- Specs (replace then insert)
DELETE FROM `product_specifications` WHERE `product_id` BETWEEN 70 AND 81;

INSERT INTO `product_specifications` (`product_id`, `spec_key`, `spec_value`) VALUES
  (70, 'Target customers', 'Households, sustainability enthusiasts'),
  (70, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (70, 'Catalog section', '01 / FOOD WASTE RECYCLER'),
  (71, 'Target customers', 'Universities, robotics developers'),
  (71, 'Shipping status', 'Confirm shipping status'),
  (71, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (71, 'Catalog section', '02 / HUMANOID ROBOT'),
  (72, 'Target customers', 'Researchers, developers, technology enthusiasts'),
  (72, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (72, 'Catalog section', '03 / QUADRUPED ROBOT'),
  (73, 'Target customers', 'Homeowners, property managers'),
  (73, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (73, 'Catalog section', '04 / AUTONOMOUS YARD ROBOT'),
  (74, 'Target customers', 'Apartment residents, gardening enthusiasts'),
  (74, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (74, 'Catalog section', '05 / FOG-BASED INDOOR GARDEN'),
  (75, 'Target customers', 'Families, pet owners, remote caregivers'),
  (75, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (75, 'Catalog section', '06 / MOBILE COMPANION ROBOT'),
  (76, 'Target customers', 'Travelers, international business teams'),
  (76, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (76, 'Catalog section', '07 / AI INTERPRETER EARBUDS'),
  (77, 'Target customers', 'Managers, recruiters, consultants'),
  (77, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (77, 'Catalog section', '08 / WEARABLE AI NOTE TAKER'),
  (78, 'Target customers', 'Nature lovers, families, schools'),
  (78, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (78, 'Catalog section', '09 / AI BIRD RECOGNITION FEEDER'),
  (79, 'Target customers', 'Homeowners, apartment residents'),
  (79, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (79, 'Catalog section', '10 / WINDOW-CLEANING ROBOT'),
  (80, 'Target customers', 'Home cooks, barbecue enthusiasts'),
  (80, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (80, 'Catalog section', '11 / AI COOKING GRILL'),
  (81, 'Target customers', 'Busy households, early adopters'),
  (81, 'Price note', 'Observed listing or indicative starting price; recheck before publication'),
  (81, 'Catalog section', '12 / ROBOT VACUUM WITH ROBOTIC ARM');

-- Inventory (in stock so UI can show/purchase)
INSERT INTO `inventories` (`id`, `active`, `available_quantity`, `created_at`, `currency`, `price`, `reserved_quantity`, `sold_quantity`, `updated_at`, `product_id`, `max_quantity_per_purchase`)
VALUES
  (70, 1, '25.00', '2026-12-03 22:19:07', 'USD', '999.00', '0.00', '0.00', NOW(6), 70, '5.00'),
  (71, 1, '8.00', '2026-12-03 22:19:07', 'USD', '4900.00', '0.00', '0.00', NOW(6), 71, '1.00'),
  (72, 1, '12.00', '2026-12-03 22:19:07', 'USD', '1600.00', '0.00', '0.00', NOW(6), 72, '1.00'),
  (73, 1, '6.00', '2026-12-03 22:19:07', 'USD', '7399.00', '0.00', '0.00', NOW(6), 73, '1.00'),
  (74, 1, '20.00', '2026-12-03 22:19:07', 'USD', '749.99', '0.00', '0.00', NOW(6), 74, '5.00'),
  (75, 1, '18.00', '2026-12-03 22:19:07', 'USD', '789.00', '0.00', '0.00', NOW(6), 75, '5.00'),
  (76, 1, '40.00', '2026-12-03 22:19:07', 'USD', '359.20', '0.00', '0.00', NOW(6), 76, '5.00'),
  (77, 1, '35.00', '2026-12-03 22:19:07', 'USD', '142.99', '0.00', '0.00', NOW(6), 77, '5.00'),
  (78, 1, '30.00', '2026-12-03 22:19:07', 'USD', '199.00', '0.00', '0.00', NOW(6), 78, '5.00'),
  (79, 1, '22.00', '2026-12-03 22:19:07', 'USD', '337.00', '0.00', '0.00', NOW(6), 79, '5.00'),
  (80, 1, '15.00', '2026-12-03 22:19:07', 'USD', '349.99', '0.00', '0.00', NOW(6), 80, '5.00'),
  (81, 1, '10.00', '2026-12-03 22:19:07', 'USD', '1299.99', '0.00', '0.00', NOW(6), 81, '5.00')
ON DUPLICATE KEY UPDATE
  `active` = 1,
  `available_quantity` = VALUES(`available_quantity`),
  `currency` = VALUES(`currency`),
  `price` = VALUES(`price`),
  `max_quantity_per_purchase` = VALUES(`max_quantity_per_purchase`),
  `updated_at` = NOW(6),
  `product_id` = VALUES(`product_id`);
