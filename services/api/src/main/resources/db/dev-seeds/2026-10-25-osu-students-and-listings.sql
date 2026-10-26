-- Cribby development seed: 15 fictional OSU students and 25 synthetic Columbus listings.
-- Run with: psql -v ON_ERROR_STOP=1 -v expected_database=roommate_marketplace -f <this-file>
-- Account credentials are stored below only as a BCrypt cost-12 hash.
-- Addresses are deliberately synthetic and are not verified rental inventory.
\if :{?expected_database}
\else
\echo 'expected_database is required'
\quit 3
\endif

SELECT 1 / (current_database() = :'expected_database')::integer;

BEGIN;

WITH seed(first_name,last_name,email,bio,gender) AS (
  VALUES
  ('Maya','Patel','cribby.seed.osu01@example.com','Computer science junior who enjoys climbing, meal prep, and a calm study space.','WOMAN'),
  ('Ethan','Brooks','cribby.seed.osu02@example.com','Mechanical engineering senior who keeps shared spaces organized and follows Buckeye football.','MAN'),
  ('Sofia','Ramirez','cribby.seed.osu03@example.com','Business student who likes coffee shops, intramural soccer, and friendly shared dinners.','WOMAN'),
  ('Noah','Kim','cribby.seed.osu04@example.com','Biology major balancing lab work with running and quiet evenings.','MAN'),
  ('Avery','Johnson','cribby.seed.osu05@example.com','Psychology student who values open communication and a welcoming home.','NON_BINARY'),
  ('Liam','Chen','cribby.seed.osu06@example.com','Economics junior who enjoys cycling, cooking, and tidy common areas.','MAN'),
  ('Zoe','Williams','cribby.seed.osu07@example.com','Data analytics student who studies early and spends weekends exploring Columbus.','WOMAN'),
  ('Caleb','Martinez','cribby.seed.osu08@example.com','Nursing student with an early clinical schedule and a considerate routine.','MAN'),
  ('Nina','Shah','cribby.seed.osu09@example.com','Architecture student who enjoys sketching, plants, and collaborative creative spaces.','WOMAN'),
  ('Miles','Thompson','cribby.seed.osu10@example.com','Mathematics major who likes board games, libraries, and low-key weeknights.','MAN'),
  ('Layla','Davis','cribby.seed.osu11@example.com','Finance senior who enjoys fitness classes and keeping a predictable household budget.','WOMAN'),
  ('Owen','Nguyen','cribby.seed.osu12@example.com','Public health student interested in community service and outdoor activities.','MAN'),
  ('Priya','Singh','cribby.seed.osu13@example.com','Electrical engineering junior who enjoys music, robotics, and respectful quiet hours.','WOMAN'),
  ('Jordan','Lee','cribby.seed.osu14@example.com','Chemistry graduate student who cooks often and prefers a smoke-free home.','NON_BINARY'),
  ('Camila','Torres','cribby.seed.osu15@example.com','Communications student who is social, considerate, and active in campus organizations.','WOMAN')
)
INSERT INTO users(created_at,updated_at,first_name,last_name,email,password,phone_number,university_name,user_type,role,
                  email_verified,student_verified,alumni_verified,phone_verified,id_verified,profile_photo_url,bio,gender)
SELECT CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,first_name,last_name,email,
       '$2y$12$4xVg1KYRrg2iZMLRXGcTVOgfkJTpRQU6ZapVArd0r3afuj.lqbH1.',NULL,
       'The Ohio State University','STUDENT','USER',TRUE,TRUE,FALSE,FALSE,FALSE,NULL,bio,gender
FROM seed
ON CONFLICT (email) DO NOTHING;

WITH profile(email,display_name,bio,budget_min,budget_max,move_in,room_type,cleanliness,sleep,social,guests,smoking,pets,notes) AS (
  VALUES
  ('cribby.seed.osu01@example.com','Maya P.','Seeking a bright place with reliable Wi-Fi and a quiet desk area.',750,1100,DATE '2027-01-05','PRIVATE_ROOM','VERY_TIDY','EARLY_BIRD','BALANCED','OCCASIONAL','NON_SMOKING','PET_FRIENDLY','Quiet on weeknights; happy to share occasional meals.'),
  ('cribby.seed.osu02@example.com','Ethan B.','Looking for a practical North Campus house with parking.',650,950,DATE '2027-05-15','PRIVATE_ROOM','BALANCED','FLEXIBLE','SOCIAL','FREQUENT','OUTSIDE_ONLY','HAS_PETS','Friendly household with clear cleaning rotations preferred.'),
  ('cribby.seed.osu03@example.com','Sofia R.','Hoping for a social apartment close to campus and transit.',700,1050,DATE '2027-08-01','PRIVATE_ROOM','BALANCED','NIGHT_OWL','SOCIAL','FREQUENT','NON_SMOKING','PET_FRIENDLY','Enjoys shared dinners and respectful guests.'),
  ('cribby.seed.osu04@example.com','Noah K.','Needs a quiet home convenient to labs and running paths.',600,900,DATE '2027-06-01','PRIVATE_ROOM','VERY_TIDY','EARLY_BIRD','QUIET','RARE','NON_SMOKING','NO_PETS','Early schedule and prefers low-noise evenings.'),
  ('cribby.seed.osu05@example.com','Avery J.','Interested in an inclusive household with good communication.',700,1000,DATE '2027-07-15','PRIVATE_ROOM','BALANCED','FLEXIBLE','BALANCED','OCCASIONAL','NON_SMOKING','PET_FRIENDLY','Values direct communication and shared boundaries.'),
  ('cribby.seed.osu06@example.com','Liam C.','Searching for secure bike storage and a usable kitchen.',650,950,DATE '2027-05-20','PRIVATE_ROOM','VERY_TIDY','EARLY_BIRD','BALANCED','OCCASIONAL','NON_SMOKING','NO_PETS','Cooks regularly and cleans as he goes.'),
  ('cribby.seed.osu07@example.com','Zoe W.','Would like a sunny room near a bus line.',800,1200,DATE '2027-01-10','PRIVATE_ROOM','BALANCED','EARLY_BIRD','BALANCED','OCCASIONAL','NON_SMOKING','PET_FRIENDLY','Likes a friendly but independent household.'),
  ('cribby.seed.osu08@example.com','Caleb M.','Seeking a calm home that works with rotating clinical hours.',550,850,DATE '2027-04-01','SHARED_ROOM','VERY_TIDY','EARLY_BIRD','QUIET','RARE','NON_SMOKING','NO_PETS','Needs reliable quiet hours for clinical rotations.'),
  ('cribby.seed.osu09@example.com','Nina S.','Looking for character, natural light, and space for a drafting table.',850,1300,DATE '2027-08-10','PRIVATE_ROOM','RELAXED','NIGHT_OWL','SOCIAL','OCCASIONAL','NON_SMOKING','HAS_PETS','Creative schedule; has one fictional indoor cat.'),
  ('cribby.seed.osu10@example.com','Miles T.','Prefers a simple, quiet place within biking distance.',600,900,DATE '2027-06-15','PRIVATE_ROOM','BALANCED','NIGHT_OWL','QUIET','RARE','NON_SMOKING','NO_PETS','Enjoys board games but keeps weeknights quiet.'),
  ('cribby.seed.osu11@example.com','Layla D.','Wants an apartment with a gym or nearby fitness options.',900,1500,DATE '2027-07-01','STUDIO','VERY_TIDY','EARLY_BIRD','BALANCED','OCCASIONAL','NON_SMOKING','NO_PETS','Organized and budget-conscious.'),
  ('cribby.seed.osu12@example.com','Owen N.','Seeking a bike-friendly home with outdoor space.',650,1000,DATE '2027-05-01','PRIVATE_ROOM','RELAXED','FLEXIBLE','SOCIAL','FREQUENT','OUTSIDE_ONLY','PET_FRIENDLY','Enjoys community events and weekend hikes.'),
  ('cribby.seed.osu13@example.com','Priya S.','Needs strong internet and quiet evening study time.',750,1100,DATE '2027-08-05','PRIVATE_ROOM','VERY_TIDY','NIGHT_OWL','QUIET','RARE','NON_SMOKING','NO_PETS','Late study sessions with headphones and clear quiet hours.'),
  ('cribby.seed.osu14@example.com','Jordan L.','Looking for a smoke-free place with a well-equipped kitchen.',700,1050,DATE '2027-01-15','PRIVATE_ROOM','BALANCED','FLEXIBLE','BALANCED','OCCASIONAL','NON_SMOKING','PET_FRIENDLY','Graduate-student routine and enjoys cooking.'),
  ('cribby.seed.osu15@example.com','Camila T.','Would enjoy a friendly South Campus household.',650,1000,DATE '2027-08-01','SHARED_ROOM','RELAXED','NIGHT_OWL','SOCIAL','FREQUENT','NON_SMOKING','PET_FRIENDLY','Social and communicative about guests and shared plans.')
)
INSERT INTO user_profiles(user_id,display_name,profile_photo_url,university,bio,city,roommate_preferences,budget_min,budget_max,
 preferred_move_in_date,preferred_room_type,cleanliness_preference,sleep_schedule,social_preference,guest_preference,
 smoking_preference,pet_preference,roommate_profile_visible,created_at,updated_at)
SELECT u.id,p.display_name,NULL,'The Ohio State University',p.bio,'Columbus',p.notes,p.budget_min,p.budget_max,p.move_in,
 p.room_type,p.cleanliness,p.sleep,p.social,p.guests,p.smoking,p.pets,TRUE,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
FROM profile p JOIN users u ON u.email=p.email
WHERE NOT EXISTS (SELECT 1 FROM user_profiles up WHERE up.user_id=u.id);

WITH seed(n,owner,title,description,neighborhood,rent,utilities,deposit,est_util,property_type,beds,avail_beds,baths,sqft,
 furnished,bathroom,room_sqft,available_from,min_months,max_months,flexibility,parking,laundry,pets,smoking,guests,room_type,gender,status,address) AS (
 VALUES
 (1,1,'North Campus Private Room','Private-room price in a four-bedroom student house. Sunny second-floor room, shared kitchen, and an easy walk to campus.','University District / North Campus',825,TRUE,825,0,'HOUSE',4,1,2.0,1650,'PARTIALLY_FURNISHED','SHARED',145,DATE '2027-01-05',6,12,'FLEXIBLE_TERM','OFF_STREET','ON_SITE','CASE_BY_CASE','NOT_ALLOWED','LIMITED','PRIVATE_ROOM','ANY','AVAILABLE','100 Seedling Lane, Columbus, OH 43201'),
 (2,2,'Lane Avenue Study-Friendly Room','Private-room price in a quiet three-bedroom apartment designed for students who value study time.','University District / North Campus',895,FALSE,895,85,'APARTMENT',3,1,2.0,1200,'UNFURNISHED','SHARED',130,DATE '2027-05-15',12,12,'FIXED_TERM','STREET','IN_UNIT','NOT_ALLOWED','NOT_ALLOWED','LIMITED','PRIVATE_ROOM','ANY','AVAILABLE','102 Seedling Lane, Columbus, OH 43201'),
 (3,3,'Northwood Shared Room','Per-person price for one shared bedroom in a two-bedroom apartment near campus bus routes.','University District / North Campus',575,TRUE,575,0,'APARTMENT',2,1,1.0,850,'FURNISHED','SHARED',180,DATE '2027-08-01',9,12,'FLEXIBLE_TERM','STREET','ON_SITE','NOT_ALLOWED','NOT_ALLOWED','ALLOWED','SHARED_ROOM','ANY','AVAILABLE','104 Seedling Lane, Columbus, OH 43201'),
 (4,4,'Compact Campus Studio','Whole-unit studio price with an efficient kitchen and dedicated study nook.','University District / North Campus',1195,FALSE,1195,110,'APARTMENT',1,1,1.0,430,'UNFURNISHED','PRIVATE',NULL,DATE '2027-06-01',12,12,'FIXED_TERM','NONE','ON_SITE','CATS_ALLOWED','NOT_ALLOWED','LIMITED','STUDIO','ANY','AVAILABLE','106 Seedling Lane, Columbus, OH 43201'),
 (5,5,'Neil Avenue House Room','Private-room price in a five-bedroom house with generous common space and a fenced yard.','University District / North Campus',780,FALSE,600,95,'HOUSE',5,2,2.0,2100,'UNFURNISHED','SHARED',150,DATE '2027-07-15',6,12,'FLEXIBLE_TERM','OFF_STREET','IN_UNIT','CATS_AND_DOGS_ALLOWED','OUTDOOR_ONLY','CASE_BY_CASE','PRIVATE_ROOM','ANY','AVAILABLE','108 Seedling Lane, Columbus, OH 43201'),
 (6,6,'High Street One Bedroom','Whole-unit one-bedroom apartment price. Secure entry, dishwasher, and quick campus access.','University District / North Campus',1395,FALSE,1395,120,'APARTMENT',1,1,1.0,610,'UNFURNISHED','PRIVATE',NULL,DATE '2027-05-20',12,12,'FIXED_TERM','GARAGE','IN_UNIT','CATS_ALLOWED','NOT_ALLOWED','LIMITED','OTHER','ANY','AVAILABLE','110 Seedling Lane, Columbus, OH 43201'),
 (7,7,'North Campus Two Bedroom','Whole-unit two-bedroom price, suitable for two roommates splitting rent.','University District / North Campus',2150,FALSE,1800,140,'APARTMENT',2,2,2.0,980,'PARTIALLY_FURNISHED','PRIVATE',NULL,DATE '2027-01-10',12,12,'FIXED_TERM','OFF_STREET','IN_UNIT','CASE_BY_CASE','NOT_ALLOWED','ALLOWED','OTHER','ANY','AVAILABLE','112 Seedling Lane, Columbus, OH 43201'),
 (8,8,'Budget Room Near Wexner','Private-room price in a simple three-bedroom unit with reliable transit access.','University District / North Campus',690,TRUE,500,0,'APARTMENT',3,1,1.0,1050,'FURNISHED','SHARED',115,DATE '2027-04-01',6,12,'FLEXIBLE_TERM','STREET','ON_SITE','NOT_ALLOWED','NOT_ALLOWED','NO_OVERNIGHT_GUESTS','PRIVATE_ROOM','ANY','AVAILABLE','114 Seedling Lane, Columbus, OH 43201'),
 (9,9,'Modern North Campus Room','Private-room price in a renovated townhouse with in-unit laundry.','University District / North Campus',1025,FALSE,1025,75,'TOWNHOUSE',3,1,2.5,1550,'PARTIALLY_FURNISHED','PRIVATE',155,DATE '2027-08-10',12,12,'FIXED_TERM','GARAGE','IN_UNIT','CATS_ALLOWED','NOT_ALLOWED','CASE_BY_CASE','PRIVATE_ROOM','ANY','PENDING','116 Seedling Lane, Columbus, OH 43201'),
 (10,10,'Weinland Park Garden Room','Private-room price in a four-bedroom home with a shared garden and porch.','South Campus / Weinland Park',735,FALSE,600,90,'HOUSE',4,1,2.0,1700,'UNFURNISHED','SHARED',140,DATE '2027-06-15',6,12,'FLEXIBLE_TERM','STREET','IN_UNIT','CASE_BY_CASE','OUTDOOR_ONLY','ALLOWED','PRIVATE_ROOM','ANY','AVAILABLE','200 Buckeye Test Way, Columbus, OH 43201'),
 (11,11,'South Campus Furnished Room','Private-room price including furnishings and utilities in a three-bedroom apartment.','South Campus / Weinland Park',925,TRUE,925,0,'APARTMENT',3,1,2.0,1150,'FURNISHED','SHARED',135,DATE '2027-07-01',9,12,'FLEXIBLE_TERM','OFF_STREET','IN_UNIT','NOT_ALLOWED','NOT_ALLOWED','LIMITED','PRIVATE_ROOM','ANY','AVAILABLE','202 Buckeye Test Way, Columbus, OH 43201'),
 (12,12,'Shared Room by Summit','Per-person price for a furnished shared bedroom with a large common kitchen.','South Campus / Weinland Park',525,TRUE,400,0,'HOUSE',4,1,2.0,1800,'FURNISHED','SHARED',190,DATE '2027-05-01',4,12,'FLEXIBLE_TERM','STREET','ON_SITE','CASE_BY_CASE','NOT_ALLOWED','ALLOWED','SHARED_ROOM','ANY','AVAILABLE','204 Buckeye Test Way, Columbus, OH 43201'),
 (13,13,'South Campus Loft Studio','Whole-unit studio price in a loft-style apartment with high ceilings.','South Campus / Weinland Park',1275,FALSE,1275,105,'APARTMENT',1,1,1.0,500,'PARTIALLY_FURNISHED','PRIVATE',NULL,DATE '2027-08-05',12,12,'FIXED_TERM','NONE','IN_UNIT','CATS_ALLOWED','NOT_ALLOWED','LIMITED','STUDIO','ANY','AVAILABLE','206 Buckeye Test Way, Columbus, OH 43201'),
 (14,14,'Two Bedroom Near Gateway','Whole-unit two-bedroom apartment price with split bedrooms and two baths.','South Campus / Weinland Park',2250,FALSE,2000,150,'APARTMENT',2,2,2.0,1050,'UNFURNISHED','PRIVATE',NULL,DATE '2027-01-15',12,12,'FIXED_TERM','GARAGE','IN_UNIT','CASE_BY_CASE','NOT_ALLOWED','ALLOWED','OTHER','ANY','OCCUPIED','208 Buckeye Test Way, Columbus, OH 43201'),
 (15,15,'Weinland Five Bedroom House','Whole-house price for five bedrooms; ideal for an established roommate group.','South Campus / Weinland Park',3200,FALSE,2500,280,'HOUSE',5,5,2.5,2300,'UNFURNISHED','SHARED',NULL,DATE '2027-08-01',12,12,'FIXED_TERM','OFF_STREET','IN_UNIT','DOGS_ALLOWED','OUTDOOR_ONLY','CASE_BY_CASE','OTHER','ANY','AVAILABLE','210 Buckeye Test Way, Columbus, OH 43201'),
 (16,1,'Old North Cozy Room','Private-room price in a classic duplex with hardwood floors and a shared porch.','Old North Columbus',775,FALSE,650,85,'HOUSE',3,1,1.5,1400,'PARTIALLY_FURNISHED','SHARED',125,DATE '2027-02-01',6,12,'FLEXIBLE_TERM','STREET','IN_UNIT','CATS_ALLOWED','NOT_ALLOWED','LIMITED','PRIVATE_ROOM','ANY','AVAILABLE','300 Scarlet Sample Street, Columbus, OH 43202'),
 (17,2,'Old North One Bedroom','Whole-unit one-bedroom price near cafes and the Olentangy Trail.','Old North Columbus',1325,FALSE,1325,115,'APARTMENT',1,1,1.0,640,'UNFURNISHED','PRIVATE',NULL,DATE '2027-06-01',12,12,'FIXED_TERM','OFF_STREET','ON_SITE','NOT_ALLOWED','NOT_ALLOWED','LIMITED','OTHER','ANY','AVAILABLE','302 Scarlet Sample Street, Columbus, OH 43202'),
 (18,3,'Hudson Street Private Suite','Private-room price with a private bathroom in a four-bedroom townhouse.','Old North Columbus',1080,FALSE,1080,80,'TOWNHOUSE',4,1,3.0,1900,'FURNISHED','PRIVATE',170,DATE '2027-07-01',9,12,'FLEXIBLE_TERM','GARAGE','IN_UNIT','CASE_BY_CASE','NOT_ALLOWED','ALLOWED','PRIVATE_ROOM','ANY','PENDING','304 Scarlet Sample Street, Columbus, OH 43202'),
 (19,4,'Old North Shared Room','Per-person shared-room price in a relaxed student house near bus service.','Old North Columbus',495,TRUE,350,0,'HOUSE',4,1,2.0,1750,'FURNISHED','SHARED',185,DATE '2027-05-10',3,12,'MONTH_TO_MONTH','STREET','ON_SITE','CATS_AND_DOGS_ALLOWED','OUTDOOR_ONLY','CASE_BY_CASE','SHARED_ROOM','ANY','AVAILABLE','306 Scarlet Sample Street, Columbus, OH 43202'),
 (20,5,'Olentangy Trail Two Bedroom','Whole-unit two-bedroom price with balcony and trail access.','Old North Columbus',1950,FALSE,1750,135,'APARTMENT',2,2,1.5,960,'UNFURNISHED','PRIVATE',NULL,DATE '2027-08-01',12,12,'FIXED_TERM','OFF_STREET','IN_UNIT','CATS_ALLOWED','NOT_ALLOWED','ALLOWED','OTHER','ANY','AVAILABLE','308 Scarlet Sample Street, Columbus, OH 43202'),
 (21,6,'Victorian Village Room','Private-room price in a restored three-bedroom home with original details.','Victorian Village / Harrison West',995,FALSE,900,95,'HOUSE',3,1,2.0,1600,'PARTIALLY_FURNISHED','SHARED',150,DATE '2027-03-01',6,12,'FLEXIBLE_TERM','STREET','IN_UNIT','CASE_BY_CASE','NOT_ALLOWED','LIMITED','PRIVATE_ROOM','ANY','AVAILABLE','400 Gray Demo Avenue, Columbus, OH 43201'),
 (22,7,'Harrison West Studio','Whole-unit studio price with in-unit laundry and nearby trail access.','Victorian Village / Harrison West',1375,FALSE,1375,100,'APARTMENT',1,1,1.0,520,'UNFURNISHED','PRIVATE',NULL,DATE '2027-06-15',12,12,'FIXED_TERM','GARAGE','IN_UNIT','CATS_ALLOWED','NOT_ALLOWED','LIMITED','STUDIO','ANY','AVAILABLE','402 Gray Demo Avenue, Columbus, OH 43215'),
 (23,8,'Victorian Village Three Bedroom','Whole-unit three-bedroom price in a spacious townhouse with a rooftop deck.','Victorian Village / Harrison West',2850,FALSE,2400,210,'TOWNHOUSE',3,3,2.5,1750,'UNFURNISHED','PRIVATE',NULL,DATE '2027-08-01',12,12,'FIXED_TERM','GARAGE','IN_UNIT','CASE_BY_CASE','NOT_ALLOWED','ALLOWED','OTHER','ANY','OCCUPIED','404 Gray Demo Avenue, Columbus, OH 43215'),
 (24,9,'Clintonville Garden Apartment','Whole-unit one-bedroom garden apartment price with a separate entrance.','Clintonville / Northwood Park',1225,TRUE,1000,0,'APARTMENT',1,1,1.0,675,'PARTIALLY_FURNISHED','PRIVATE',NULL,DATE '2027-04-15',6,12,'FLEXIBLE_TERM','OFF_STREET','ON_SITE','CATS_ALLOWED','NOT_ALLOWED','LIMITED','OTHER','ANY','AVAILABLE','500 Carmen Fiction Road, Columbus, OH 43202'),
 (25,10,'Northwood Park House Room','Private-room price in a quiet four-bedroom home with a large backyard.','Clintonville / Northwood Park',850,FALSE,700,90,'HOUSE',4,1,2.0,1900,'UNFURNISHED','SHARED',155,DATE '2027-07-01',6,12,'FLEXIBLE_TERM','OFF_STREET','IN_UNIT','DOGS_ALLOWED','NOT_ALLOWED','CASE_BY_CASE','PRIVATE_ROOM','ANY','PENDING','502 Carmen Fiction Road, Columbus, OH 43202')
)
INSERT INTO listings(created_at,updated_at,owner_id,title,description,city,neighborhood,university_name,monthly_rent,
 utilities_included,security_deposit,estimated_monthly_utilities,additional_fees,additional_fees_description,property_type,
 total_bedrooms,bedrooms_available,total_bathrooms,property_square_feet,furnished_status,bathroom_type,room_square_feet,
 available_from,minimum_lease_months,maximum_lease_months,lease_flexibility,parking_type,laundry_type,pet_policy,
 smoking_policy,guest_policy,room_type,gender_preference,status,exact_address)
SELECT CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,u.id,s.title,s.description,'Columbus',s.neighborhood,'The Ohio State University',s.rent,
 s.utilities,s.deposit,s.est_util,0,NULL,s.property_type,s.beds,s.avail_beds,s.baths,s.sqft,s.furnished,s.bathroom,s.room_sqft,
 s.available_from,s.min_months,s.max_months,s.flexibility,s.parking,s.laundry,s.pets,s.smoking,s.guests,s.room_type,s.gender,s.status,s.address
FROM seed s JOIN users u ON u.email=('cribby.seed.osu'||lpad(s.owner::text,2,'0')||'@example.com')
WHERE NOT EXISTS (SELECT 1 FROM listings l WHERE l.exact_address=s.address);

WITH amenity(address, amenity) AS (
 SELECT address, amenity FROM (VALUES
 ('100 Seedling Lane, Columbus, OH 43201',ARRAY['WIFI','AIR_CONDITIONING','HEATING','KITCHEN_ACCESS','OUTDOOR_SPACE']),
 ('102 Seedling Lane, Columbus, OH 43201',ARRAY['WIFI','AIR_CONDITIONING','HEATING','KITCHEN_ACCESS','DISHWASHER']),
 ('104 Seedling Lane, Columbus, OH 43201',ARRAY['WIFI','HEATING','KITCHEN_ACCESS']),
 ('106 Seedling Lane, Columbus, OH 43201',ARRAY['AIR_CONDITIONING','HEATING','KITCHEN_ACCESS']),
 ('108 Seedling Lane, Columbus, OH 43201',ARRAY['WIFI','HEATING','KITCHEN_ACCESS','OUTDOOR_SPACE']),
 ('110 Seedling Lane, Columbus, OH 43201',ARRAY['AIR_CONDITIONING','HEATING','KITCHEN_ACCESS','DISHWASHER']),
 ('112 Seedling Lane, Columbus, OH 43201',ARRAY['WIFI','AIR_CONDITIONING','HEATING','DISHWASHER','GYM']),
 ('114 Seedling Lane, Columbus, OH 43201',ARRAY['WIFI','HEATING','KITCHEN_ACCESS']),
 ('116 Seedling Lane, Columbus, OH 43201',ARRAY['WIFI','AIR_CONDITIONING','HEATING','DISHWASHER']),
 ('200 Buckeye Test Way, Columbus, OH 43201',ARRAY['HEATING','KITCHEN_ACCESS','OUTDOOR_SPACE']),
 ('202 Buckeye Test Way, Columbus, OH 43201',ARRAY['WIFI','AIR_CONDITIONING','HEATING','DISHWASHER']),
 ('204 Buckeye Test Way, Columbus, OH 43201',ARRAY['WIFI','HEATING','KITCHEN_ACCESS']),
 ('206 Buckeye Test Way, Columbus, OH 43201',ARRAY['AIR_CONDITIONING','HEATING','KITCHEN_ACCESS']),
 ('208 Buckeye Test Way, Columbus, OH 43201',ARRAY['WIFI','AIR_CONDITIONING','HEATING','DISHWASHER','GYM']),
 ('210 Buckeye Test Way, Columbus, OH 43201',ARRAY['HEATING','KITCHEN_ACCESS','DISHWASHER','OUTDOOR_SPACE']),
 ('300 Scarlet Sample Street, Columbus, OH 43202',ARRAY['WIFI','HEATING','KITCHEN_ACCESS','OUTDOOR_SPACE']),
 ('302 Scarlet Sample Street, Columbus, OH 43202',ARRAY['AIR_CONDITIONING','HEATING','KITCHEN_ACCESS']),
 ('304 Scarlet Sample Street, Columbus, OH 43202',ARRAY['WIFI','AIR_CONDITIONING','HEATING','DISHWASHER']),
 ('306 Scarlet Sample Street, Columbus, OH 43202',ARRAY['WIFI','HEATING','KITCHEN_ACCESS','OUTDOOR_SPACE']),
 ('308 Scarlet Sample Street, Columbus, OH 43202',ARRAY['AIR_CONDITIONING','HEATING','DISHWASHER','OUTDOOR_SPACE']),
 ('400 Gray Demo Avenue, Columbus, OH 43201',ARRAY['WIFI','HEATING','KITCHEN_ACCESS','OUTDOOR_SPACE']),
 ('402 Gray Demo Avenue, Columbus, OH 43215',ARRAY['AIR_CONDITIONING','HEATING','KITCHEN_ACCESS','GYM']),
 ('404 Gray Demo Avenue, Columbus, OH 43215',ARRAY['WIFI','AIR_CONDITIONING','DISHWASHER','OUTDOOR_SPACE']),
 ('500 Carmen Fiction Road, Columbus, OH 43202',ARRAY['WIFI','HEATING','KITCHEN_ACCESS','OUTDOOR_SPACE']),
 ('502 Carmen Fiction Road, Columbus, OH 43202',ARRAY['WIFI','AIR_CONDITIONING','HEATING','KITCHEN_ACCESS','OUTDOOR_SPACE'])
 ) v(address, amenities) CROSS JOIN LATERAL unnest(v.amenities) amenity
)
INSERT INTO listing_amenities(listing_id,amenity)
SELECT l.id,a.amenity FROM amenity a JOIN listings l ON l.exact_address=a.address
ON CONFLICT (listing_id,amenity) DO NOTHING;

COMMIT;
