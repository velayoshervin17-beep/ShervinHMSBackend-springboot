-- Sample hospital for HMS: 7 wards, 35 rooms, 92 beds, 14 doctors, 42 nurses, 120 patients, with admissions, orders,
-- medication, vital signs, nursing tasks, appointments and leave. Every person in it is made up.
--
-- BEFORE YOU RUN IT
--   Start the backend once on the database, so the tables, roles and departments exist.
--
-- TWO WAYS TO RUN IT (use one, a second run changes nothing)
--   1. Let the backend do it: set APP_SEED_SAMPLE_ENABLED=true and start it.
--   2. Import this file: psql "<connection>" -f hospital-sample-data.sql, or open it in the pgAdmin Query Tool and run all.
--
-- GOOD TO KNOW
--   * It only adds records. Nothing you already have is changed or removed. Either all of it is saved or none of it.
--   * Dates count from the moment you run it, so there are always appointments to come. They use the time zone of the
--     connection. If your database runs in another time zone, first run:  SET TIME ZONE 'Asia/Manila';
--   * Every sample account signs in with password@123 and has to choose a new password the first time. Before real
--     patients are kept online, deactivate these accounts: anyone who knows the pattern of the emails could try them.
--     doctor01 to doctor14, nurse01 to nurse42, supervisor01, supervisor02, admission01, admission02, frontdesk01 and
--     frontdesk02, all @sample.hms.local. There is no sample administrator.

DO $sample$
DECLARE
    c_password constant text := '$2a$10$7NQt82ZCPd5xnrbprV5pTeH2pBwqiB4f.vqt4UzO41eigSl4oN27m';  -- password@123
    c_days     constant text[] := ARRAY['MON','TUE','WED','THU','FRI','SAT','SUN'];
    v_now      constant timestamp := date_trunc('minute', LOCALTIMESTAMP);
    v_today    constant date := CURRENT_DATE;

    -- code, ward, floor, type of ward, room type, rooms, beds in each room, first room number
    c_wards constant jsonb := '[
        ["MED","Medical Ward","2nd floor","General","Ward",6,4,210],
        ["SUR","Surgical Ward","3rd floor","Surgical","Ward",5,4,310],
        ["PED","Children''s Ward","4th floor","Pediatric","Ward",4,4,410],
        ["OBG","Maternity Ward","4th floor","Maternity","Semi-private",4,2,430],
        ["CAR","Heart Ward","5th floor","Cardiac","Semi-private",4,2,510],
        ["PUL","Lung Ward","5th floor","Pulmonary","Semi-private",4,2,530],
        ["ICU","Intensive Care Unit","6th floor","Intensive care","ICU bay",8,1,610]]';

    -- department, specialty, first name, last name
    c_doctors constant jsonb := '[
        ["MED","Internal Medicine","Andrea","Lim"],["MED","Internal Medicine","Rafael","Soriano"],
        ["SUR","General Surgery","Miguel","Tan"],["SUR","General Surgery","Patricia","Ocampo"],
        ["PED","Pediatrics","Camille","Navarro"],["PED","Pediatrics","Joshua","Salazar"],
        ["OBG","Obstetrics & Gynecology","Isabel","Fernandez"],["OBG","Obstetrics & Gynecology","Teresa","Magsaysay"],
        ["CAR","Cardiology","Victor","Chua"],["CAR","Cardiology","Elena","Rosales"],
        ["PUL","Pulmonology","Gabriel","Manalo"],["PUL","Pulmonology","Lourdes","Santiago"],
        ["ICU","Intensive Care","Antonio","Velasco"],["ICU","Intensive Care","Bianca","Domingo"]]';

    -- Two usual illnesses for each department. Medicines: name, dose, unit, route, frequency, hours, instructions.
    -- Orders: category, description, frequency, responsible, instructions.
    c_cases constant jsonb := '{
      "MED":[{"reason":"High fever and body pain for 4 days","diagnosis":"Dengue fever with warning signs","final":"Dengue fever, recovered",
              "goals":"Keep hydrated and keep platelets safe until the fever is over.","plan":"IV fluids. Repeat the blood count daily. Watch for bleeding.",
              "meds":[["Paracetamol","500","mg","Oral","Every 6 hours",[6,12,18],"For fever. No aspirin or ibuprofen"],["Omeprazole","40","mg","IV","Once daily",[8],"Before breakfast"]],
              "orders":[["LABORATORY","Complete blood count with platelets","Daily","Laboratory","Call the doctor if platelets are below 50"],["DIET","Soft diet, no dark-colored food","Daily","Dietary",null],["NURSING_CARE","Check for bleeding of gums, nose and skin","Every shift","Nursing","Report any bleeding at once"]],
              "need":"Risk of bleeding","vital":[108,68,104,20,38.7,97,4]},
             {"reason":"Weakness, thirst and very high blood sugar","diagnosis":"Type 2 diabetes, uncontrolled","final":"Type 2 diabetes, controlled",
              "goals":"Bring blood sugar to the target range and teach home care.","plan":"Insulin as ordered. Diabetic diet. Foot check daily.",
              "meds":[["Insulin glargine","16","units","SC","Once daily",[21],"Rotate the injection site"],["Metformin","500","mg","Oral","Twice daily",[8,18],"With meals"]],
              "orders":[["LABORATORY","Fasting blood sugar, HbA1c","Once","Laboratory",null],["DIET","Diabetic diet, 1800 kcal","Daily","Dietary",null],["NURSING_CARE","Fingerstick blood sugar check","Every 6 hours","Nursing","Report below 70 or above 250"]],
              "need":"Blood sugar control","vital":[138,86,88,18,36.8,98,1]}],
      "SUR":[{"reason":"Severe right lower abdominal pain","diagnosis":"Acute appendicitis, after appendectomy","final":"Acute appendicitis, recovered after surgery",
              "goals":"Clean healing wound, controlled pain, back to a normal diet.","plan":"Antibiotic for 3 days. Early walking. Soft diet when tolerated.",
              "meds":[["Cefuroxime","750","mg","IV","Every 8 hours",[6,14,22],"Infuse over 30 minutes"],["Ketorolac","30","mg","IV","Every 8 hours",[8,16],"For pain"]],
              "orders":[["PROCEDURE","Wound dressing change","Daily","Surgery","Keep the wound dry"],["ACTIVITY","Walk in the hallway with help","Every 8 hours","Nursing","Stop if dizzy"],["NURSING_CARE","Wound check","Every shift","Nursing","Report redness, swelling or discharge"]],
              "need":"Wound healing","vital":[122,78,92,18,37.6,98,6]},
             {"reason":"Pain in the upper right abdomen after meals","diagnosis":"Gallstones, for gallbladder removal","final":"Gallstones, gallbladder removed",
              "goals":"Safe surgery and controlled pain.","plan":"Prepare for surgery. Nothing by mouth from midnight.",
              "meds":[["Ceftriaxone","1","g","IV","Once daily",[8],"Infuse over 30 minutes"],["Tramadol","50","mg","IV","Every 8 hours",[6,14,22],"For pain"]],
              "orders":[["IMAGING","Abdominal ultrasound","Once","Radiology",null],["DIET","Low-fat diet","Daily","Dietary",null],["NURSING_CARE","Pain check","Every 4 hours","Nursing","Give the pain medicine as ordered"]],
              "need":"Pain control","vital":[130,82,96,20,37.4,98,7]}],
      "PED":[{"reason":"Vomiting and watery stools for 2 days","diagnosis":"Acute gastroenteritis with moderate dehydration","final":"Acute gastroenteritis, resolved",
              "goals":"Correct the dehydration and return to normal feeding.","plan":"IV fluids, then oral rehydration. Record intake and output.",
              "meds":[["Oral rehydration salts","100","mL","Oral","Every 6 hours",[8,14,20],"After each loose stool"],["Zinc sulfate","20","mg","Oral","Once daily",[9],"For 10 days"]],
              "orders":[["LABORATORY","Stool examination","Once","Laboratory",null],["DIET","Small frequent feedings","Daily","Dietary",null],["NURSING_CARE","Record intake and output","Every shift","Nursing","Report no urine for 6 hours"]],
              "need":"Fluid balance","vital":[96,60,118,24,37.9,98,3]},
             {"reason":"Cough, fever and fast breathing","diagnosis":"Pneumonia in a child, moderate","final":"Pneumonia, resolved",
              "goals":"Normal breathing without oxygen and no fever.","plan":"IV antibiotic. Nebulize as ordered. Shift to oral after 48 hours without fever.",
              "meds":[["Ampicillin","500","mg","IV","Every 6 hours",[6,12,18],"Check for allergy first"],["Salbutamol nebule","2.5","mg","Inhalation","Every 8 hours",[7,15,21],null]],
              "orders":[["IMAGING","Chest X-ray","Once","Radiology",null],["DIET","Regular diet for age","Daily","Dietary",null],["NURSING_CARE","Back tapping after nebulizing","Every 8 hours","Nursing",null]],
              "need":"Easier breathing","vital":[98,62,124,32,38.5,93,3]}],
      "OBG":[{"reason":"Labor pains at 39 weeks","diagnosis":"Normal delivery, mother and baby well","final":"Normal delivery without complications",
              "goals":"Safe recovery and good breastfeeding.","plan":"Watch bleeding. Early walking. Help with breastfeeding.",
              "meds":[["Mefenamic acid","500","mg","Oral","Every 8 hours",[8,16],"After meals"],["Ferrous sulfate","325","mg","Oral","Once daily",[9],null]],
              "orders":[["DIET","Regular diet, plenty of fluids","Daily","Dietary",null],["ACTIVITY","Walk to the bathroom with help","Every 8 hours","Nursing","First 24 hours"],["NURSING_CARE","Check bleeding and the womb","Every shift","Nursing","Report heavy bleeding at once"]],
              "need":"Recovery after birth","vital":[112,72,84,18,36.9,99,3]},
             {"reason":"High blood pressure at 34 weeks","diagnosis":"Preeclampsia, for close monitoring","final":"Preeclampsia, stable",
              "goals":"Keep blood pressure below 150/100 and prevent seizures.","plan":"Bed rest on the left side. Check the baby''s heartbeat every shift.",
              "meds":[["Methyldopa","250","mg","Oral","Every 8 hours",[6,14,22],null],["Calcium carbonate","500","mg","Oral","Twice daily",[8,18],"With meals"]],
              "orders":[["LABORATORY","Urine protein","Daily","Laboratory",null],["DIET","Low-salt diet","Daily","Dietary",null],["NURSING_CARE","Check the baby''s heartbeat","Every shift","Nursing","Report below 110 or above 160"]],
              "need":"Blood pressure control","vital":[148,96,90,18,36.8,98,2]}],
      "CAR":[{"reason":"Shortness of breath and swollen legs","diagnosis":"Congestive heart failure","final":"Congestive heart failure, stable",
              "goals":"Remove extra fluid and breathe easily lying down.","plan":"Limit fluids to 1 liter a day. Weigh daily.",
              "meds":[["Furosemide","40","mg","IV","Twice daily",[8,16],"Check blood pressure first"],["Losartan","50","mg","Oral","Once daily",[9],"Hold if systolic is below 100"]],
              "orders":[["IMAGING","Echocardiogram","Once","Cardiology",null],["DIET","Low-salt diet, 1 liter of fluids a day","Daily","Dietary",null],["NURSING_CARE","Weigh the patient","Daily","Nursing","Before breakfast"]],
              "need":"Less fluid","vital":[144,90,96,24,36.7,93,2]},
             {"reason":"Chest pain when climbing stairs","diagnosis":"Unstable angina","final":"Angina, stable on medicine",
              "goals":"No chest pain and a stable heart rhythm.","plan":"Rest. ECG when there is chest pain. Continue blood thinners.",
              "meds":[["Aspirin","80","mg","Oral","Once daily",[8],"After breakfast"],["Atorvastatin","40","mg","Oral","Once daily",[21],null],["Enoxaparin","60","mg","SC","Every 12 hours",[9,21],"Watch for bleeding"]],
              "orders":[["LABORATORY","Troponin I","Once","Laboratory",null],["ACTIVITY","Bed rest with bathroom privileges","Every shift","Nursing",null],["NURSING_CARE","Ask about chest pain","Every 4 hours","Nursing","Do an ECG and call the doctor if there is pain"]],
              "need":"Chest pain","vital":[136,84,82,18,36.6,97,3]}],
      "PUL":[{"reason":"Cough with phlegm, fever and shortness of breath","diagnosis":"Community-acquired pneumonia","final":"Community-acquired pneumonia, resolved",
              "goals":"Clear the infection and keep oxygen saturation at 95% or higher.","plan":"IV antibiotic. Oxygen as needed. Raise the head of the bed.",
              "meds":[["Ceftriaxone","2","g","IV","Once daily",[9],"Infuse over 30 minutes"],["Azithromycin","500","mg","Oral","Once daily",[12],"For 5 days"]],
              "orders":[["IMAGING","Chest X-ray","Once","Radiology","Compare with the first X-ray"],["DIET","Regular diet","Daily","Dietary",null],["NURSING_CARE","Deep breathing and coughing exercise","Every 8 hours","Nursing",null]],
              "need":"Easier breathing","vital":[126,80,104,24,38.4,92,4]},
             {"reason":"Wheezing that does not improve with the inhaler","diagnosis":"Acute asthma attack","final":"Acute asthma attack, resolved",
              "goals":"No wheezing and correct inhaler use.","plan":"Nebulize as ordered. Teach the inhaler technique before going home.",
              "meds":[["Salbutamol nebule","2.5","mg","Inhalation","Every 6 hours",[6,12,18],null],["Prednisone","40","mg","Oral","Once daily",[8],"After breakfast"]],
              "orders":[["LABORATORY","Arterial blood gas","Once","Laboratory",null],["DIET","Regular diet, no known triggers","Daily","Dietary",null],["NURSING_CARE","Listen to the lungs","Every shift","Nursing","Report more wheezing"]],
              "need":"Easier breathing","vital":[128,82,108,26,37.0,92,2]}],
      "ICU":[{"reason":"Very low blood pressure and confusion","diagnosis":"Sepsis from a urinary infection","final":"Sepsis, resolved",
              "goals":"Normal blood pressure without support and a clear mind.","plan":"IV antibiotic and fluids. Hourly urine output.",
              "meds":[["Meropenem","1","g","IV","Every 8 hours",[6,14,22],"Infuse over 30 minutes"],["Pantoprazole","40","mg","IV","Once daily",[8],null]],
              "orders":[["LABORATORY","Blood culture, lactate","Once","Laboratory",null],["DIET","Tube feeding as ordered","Daily","Dietary",null],["NURSING_CARE","Turn the patient","Every 4 hours","Nursing","Check the skin for sores"]],
              "need":"Skin protection","vital":[94,56,116,26,38.8,93,4]},
             {"reason":"Sudden weakness on one side of the body","diagnosis":"Stroke caused by a blood clot","final":"Stroke, for rehabilitation",
              "goals":"Prevent another stroke and prevent choking.","plan":"Check the nerves and mind closely. Swallow test before eating.",
              "meds":[["Aspirin","80","mg","Oral","Once daily",[8],null],["Atorvastatin","40","mg","Oral","Once daily",[21],null]],
              "orders":[["IMAGING","CT scan of the head","Once","Radiology",null],["DIET","Nothing by mouth until the swallow test","Daily","Dietary",null],["NURSING_CARE","Check alertness and movement","Every 4 hours","Nursing","Report any change at once"]],
              "need":"Early signs of change","vital":[158,92,84,18,36.9,96,1]}]}';

    c_female constant text[] := ARRAY['Maria','Angela','Kristine','Jasmine','Grace','Rowena','Sheila','Aileen','Clarissa','Denise','Erika','Fatima','Gina','Hannah','Irene','Joanna','Karen','Leah','Monica','Nadine','Olivia','Pauline','Queenie','Regina','Sarah','Trisha','Ursula','Vivian','Wendy','Yolanda'];
    c_male   constant text[] := ARRAY['Adrian','Benjamin','Carlo','Daniel','Edgar','Francis','Gerald','Harold','Ivan','Jerome','Kenneth','Lorenzo','Marvin','Nathan','Oscar','Philip','Quentin','Ramon','Samuel','Timothy','Ulysses','Vincent','Wilfred','Xavier','Zachary','Alfredo','Bernard','Cesar','Dominic','Eduardo'];
    c_last   constant text[] := ARRAY['Abad','Bautista','Castillo','Dizon','Espinosa','Flores','Gonzales','Hernandez','Ignacio','Javier','Lacson','Mercado','Nolasco','Ortega','Pascual','Quizon','Ramirez','Sarmiento','Trinidad','Uy','Valdez','Yap','Zamora','Aguilar','Belmonte','Cordero','Delgado','Enriquez','Francisco','Guerrero','Alonzo','Buenaventura','Concepcion','Dimaculangan','Evangelista','Gatchalian','Hilario','Jimenez','Lozano','Marquez','Natividad'];
    c_street constant text[] := ARRAY['Mabini Street','Rizal Avenue','Luna Street','Bonifacio Street','Del Pilar Street','Quezon Avenue','Burgos Street'];
    c_city   constant text[] := ARRAY['Quezon City','Manila','Pasig City','Makati City','Marikina City','Taguig City'];
    c_blood  constant text[] := ARRAY['O+','A+','B+','O+','AB+','O-','A+','B-'];

    r record;            -- a row of the loop we are in
    s record;            -- a stay in the hospital
    m jsonb;             -- a medicine
    o jsonb;             -- an order
    v jsonb;             -- the first vital signs
    v_case jsonb;
    v_ward bigint; v_room bigint; v_bed bigint; v_id bigint; v_task bigint; v_order bigint; v_item bigint; v_allergy bigint;
    v_doctor bigint; v_nurse bigint; v_user bigint; v_doctor_user bigint; v_no text; v_name text;
    v_admitter bigint; v_supervisor bigint; v_desk bigint; v_author bigint;
    v_time timestamp; v_due timestamp; v_until timestamp; v_hours int; v_pattern text[]; v_shift text; v_status text; v_better numeric;
    v_day date; v_slot time; v_count int; i int; j int; k int;
BEGIN
    IF to_regclass('seed_history') IS NULL OR to_regclass('nurse_schedules') IS NULL THEN
        RAISE EXCEPTION 'The HMS tables are missing or older. Start the latest backend once on this database, then run this file again.';
    END IF;
    IF EXISTS (SELECT 1 FROM seed_history WHERE seeder = 'SAMPLE_HOSPITAL') THEN
        RAISE NOTICE 'The sample hospital was already added. Nothing was changed.';
        RETURN;
    END IF;
    IF (SELECT count(*) FROM roles WHERE name IN ('DOCTOR','NURSE','SUPERVISOR','ADMISSION','FRONT_DESK')) < 5
       OR (SELECT count(*) FROM departments WHERE code IN ('MED','SUR','PED','OBG','CAR','PUL','ICU')) < 7 THEN
        RAISE EXCEPTION 'The sample hospital needs the usual HMS roles and departments.';
    END IF;

    -- Lists that only live until this run is saved.
    CREATE TEMP TABLE s_staff (kind text, n int, dept text, employee_id bigint, user_id bigint, profile_id bigint) ON COMMIT DROP;
    CREATE TEMP TABLE s_bed (dept text, n int, bed_id bigint, ward_id bigint) ON COMMIT DROP;
    CREATE TEMP TABLE s_patient (pool text, n int, patient_id bigint) ON COMMIT DROP;
    CREATE TEMP TABLE s_stay (n int, dept text, patient_id bigint, bed_id bigint, ward_id bigint, doctor int, variant int,
                              started timestamp, ended timestamp) ON COMMIT DROP;

    -- ---------------------------------------------------------------------------------------------- Staff and accounts
    FOR r IN
        SELECT 'doctor' AS kind, 'DOCTOR' AS role, d.n::int AS n, d.x->>0 AS dept, d.x->>1 AS specialty, d.x->>2 AS first_name, d.x->>3 AS last_name
          FROM jsonb_array_elements(c_doctors) WITH ORDINALITY d(x, n)
        UNION ALL
        SELECT 'nurse', 'NURSE', g, c_wards->((g - 1) / 6)->>0, NULL,
               CASE WHEN g % 4 = 0 THEN c_male[1 + (g * 3) % 30] ELSE c_female[1 + (g * 7) % 30] END, c_last[1 + (g * 11 + 5) % 41]
          FROM generate_series(1, 42) g
        UNION ALL VALUES
            ('supervisor','SUPERVISOR',1,NULL,NULL,'Corazon','Villareal'), ('supervisor','SUPERVISOR',2,NULL,NULL,'Roberto','Legaspi'),
            ('admission','ADMISSION',1,NULL,NULL,'Liezl','Cabrera'), ('admission','ADMISSION',2,NULL,NULL,'Noel','Padilla'),
            ('frontdesk','FRONT_DESK',1,NULL,NULL,'Janice','Robles'), ('frontdesk','FRONT_DESK',2,NULL,NULL,'Arnel','Fajardo')
    LOOP
        v_name := r.kind || lpad(r.n::text, 2, '0') || '@sample.hms.local';
        INSERT INTO employees (first_name, last_name, email, phone, position_title, hired_at, department_id)
        VALUES (r.first_name, r.last_name, v_name, '0918000' || lpad((r.n + ascii(r.kind) * 10)::text, 4, '0'),
                CASE r.kind WHEN 'doctor' THEN r.specialty || ' doctor' WHEN 'nurse' THEN 'Staff nurse' WHEN 'supervisor' THEN 'Nurse supervisor'
                            WHEN 'admission' THEN 'Admission officer' ELSE 'Front desk officer' END,
                v_today - 400 - r.n * 23, (SELECT id FROM departments WHERE code = r.dept))
        RETURNING id INTO v_id;
        UPDATE employees SET employee_no = 'EMP-' || lpad(v_id::text, 6, '0') WHERE id = v_id;
        INSERT INTO employee_roles (employee_id, role_id) SELECT v_id, id FROM roles WHERE name = r.role;
        INSERT INTO users (employee_id, email, password_hash, role_id, must_change_password)
        SELECT v_id, v_name, c_password, id, true FROM roles WHERE name = r.role RETURNING id INTO v_user;
        v_nurse := NULL;
        IF r.kind = 'doctor' THEN
            INSERT INTO doctor_profiles (employee_id, specialty, license_no, room, slot_minutes)
            VALUES (v_id, r.specialty, 'SAMPLE-DOC-' || lpad(r.n::text, 3, '0'), 'Clinic ' || (100 + r.n), 30) RETURNING id INTO v_nurse;
        ELSIF r.kind = 'nurse' THEN
            INSERT INTO nurse_profiles (employee_id, license_no) VALUES (v_id, 'SAMPLE-NUR-' || lpad(r.n::text, 3, '0')) RETURNING id INTO v_nurse;
        END IF;
        INSERT INTO s_staff VALUES (r.kind, r.n, r.dept, v_id, v_user, v_nurse);
    END LOOP;
    SELECT user_id INTO v_supervisor FROM s_staff WHERE kind = 'supervisor' AND n = 1;
    SELECT user_id INTO v_admitter FROM s_staff WHERE kind = 'admission' AND n = 1;
    SELECT user_id INTO v_desk FROM s_staff WHERE kind = 'frontdesk' AND n = 1;

    -- ------------------------------------------------------------------------------------------- Wards, rooms and beds
    FOR r IN SELECT x->>0 AS dept, x->>1 AS name, x->>2 AS floor, x->>3 AS type, x->>4 AS room_type,
                    (x->>5)::int AS rooms, (x->>6)::int AS beds, (x->>7)::int AS first_room FROM jsonb_array_elements(c_wards) x
    LOOP
        v_name := CASE WHEN EXISTS (SELECT 1 FROM wards WHERE lower(name) = lower(r.name)) THEN r.name || ' (sample)' ELSE r.name END;
        INSERT INTO wards (name, floor, type) VALUES (v_name, r.floor, r.type) RETURNING id INTO v_ward;
        k := 0;
        FOR i IN 0 .. r.rooms - 1 LOOP
            INSERT INTO rooms (ward_id, number, type) VALUES (v_ward, (r.first_room + i)::text, r.room_type) RETURNING id INTO v_room;
            FOR j IN 1 .. r.beds LOOP
                INSERT INTO beds (room_id, number) VALUES (v_room, chr(64 + j)) RETURNING id INTO v_bed;
                k := k + 1;
                INSERT INTO s_bed VALUES (r.dept, k, v_bed, v_ward);
            END LOOP;
        END LOOP;
        -- The last two beds of the ward cannot be used now.
        UPDATE beds SET status = 'CLEANING' WHERE id = (SELECT bed_id FROM s_bed WHERE dept = r.dept AND n = k);
        UPDATE beds SET status = 'MAINTENANCE' WHERE r.dept IN ('MED','SUR') AND id = (SELECT bed_id FROM s_bed WHERE dept = r.dept AND n = k - 1);
    END LOOP;

    -- ----------------------------------------------------------------------- Nurses: one ward, two nurses for each shift
    FOR r IN SELECT s1.*, (s1.n - 1) % 6 AS place FROM s_staff s1 WHERE kind = 'nurse' ORDER BY n LOOP
        SELECT ward_id INTO v_ward FROM s_bed WHERE dept = r.dept LIMIT 1;
        INSERT INTO nurse_schedules (nurse_profile_id, ward_id, starts_on, created_by, created_at, updated_at)
        VALUES (r.profile_id, v_ward, v_today - 200, v_supervisor, v_now, v_now) RETURNING id INTO v_id;
        v_shift := (ARRAY['AM','PM','NT'])[1 + r.place / 2];
        -- The first nurse of a shift works Monday to Friday, the second Wednesday to Sunday.
        v_pattern := CASE WHEN r.place % 2 = 0 THEN c_days[1:5] ELSE c_days[3:7] END;
        INSERT INTO nurse_schedule_days (schedule_id, day_of_week, shift) SELECT v_id, d, v_shift FROM unnest(v_pattern) d;
    END LOOP;

    -- ---------------------------------------------------------------------------- Doctors: clinic days and visit length
    FOR r IN SELECT * FROM s_staff WHERE kind = 'doctor' ORDER BY n LOOP
        INSERT INTO physician_schedules (doctor_profile_id, start_time, end_time, slot_minutes, room)
        VALUES (r.profile_id, CASE WHEN r.n % 2 = 1 THEN time '08:00' ELSE time '13:00' END,
                CASE WHEN r.n % 2 = 1 THEN time '12:00' ELSE time '17:00' END, 30, 'Clinic ' || (100 + r.n)) RETURNING id INTO v_id;
        INSERT INTO physician_schedule_days (schedule_id, day_of_week)
        SELECT v_id, d FROM unnest(CASE WHEN r.n % 2 = 1 THEN ARRAY['MON','WED','FRI'] ELSE ARRAY['TUE','THU','SAT'] END) d;
    END LOOP;

    -- -------------------------------------------------------------- Patients: 20 children, 20 young mothers, 80 adults
    FOR i IN 1 .. 120 LOOP
        v_status := CASE WHEN i <= 20 THEN 'child' WHEN i <= 40 THEN 'mother' ELSE 'adult' END;
        v_name := CASE WHEN v_status = 'mother' OR i % 2 = 0 THEN 'FEMALE' ELSE 'MALE' END;
        v_day := CASE v_status WHEN 'child' THEN v_today - 500 - i * 211 WHEN 'mother' THEN v_today - 7400 - i * 160 ELSE v_today - 9000 - i * 163 END;
        v_no := c_last[1 + (i * 17) % 41];
        INSERT INTO patients (patient_no, first_name, last_name, middle_name, middle_initial, date_of_birth, sex, phone, address,
                              emergency_contact, emergency_contact_phone, blood_type, registered_on, created_by)
        VALUES ('PT-NEW-' || i, CASE WHEN v_name = 'FEMALE' THEN c_female[1 + (i * 13) % 30] ELSE c_male[1 + (i * 13) % 30] END, v_no,
                c_last[1 + (i * 5 + 3) % 41], left(c_last[1 + (i * 5 + 3) % 41], 1), v_day, v_name, '0917000' || lpad((1000 + i)::text, 4, '0'),
                (i * 3) || ' ' || c_street[1 + i % 7] || ', ' || c_city[1 + i % 6],
                CASE WHEN v_name = 'FEMALE' THEN c_male[1 + (i * 7) % 30] ELSE c_female[1 + (i * 7) % 30] END || ' ' || v_no,
                '0917000' || lpad((2000 + i)::text, 4, '0'), c_blood[1 + i % 8], v_today - 160 - i, v_desk) RETURNING id INTO v_id;
        UPDATE patients SET patient_no = 'PT-' || lpad(v_id::text, 6, '0') WHERE id = v_id;
        INSERT INTO s_patient VALUES (v_status, CASE v_status WHEN 'child' THEN i WHEN 'mother' THEN i - 20 ELSE i - 40 END, v_id);

        SELECT user_id INTO v_doctor_user FROM s_staff WHERE kind = 'doctor' AND n = 1 + i % 14;
        IF i % 5 = 0 THEN
            INSERT INTO patient_allergies (patient_id, allergen, reaction, severity)
            VALUES (v_id, (ARRAY['Penicillin','Shellfish','Ibuprofen','Peanuts'])[1 + (i / 5) % 4], (ARRAY['Hives','Itching','Swelling of the face','Rash'])[1 + (i / 5) % 4],
                    (ARRAY['SEVERE','MILD','MODERATE'])[1 + (i / 5) % 3]) RETURNING id INTO v_allergy;
            INSERT INTO patient_flags (patient_id, allergy_id, type, label)
            SELECT v_id, v_allergy, 'ALLERGY', allergen || ' allergy' FROM patient_allergies WHERE id = v_allergy;
        END IF;
        IF i % 9 = 0 THEN
            INSERT INTO patient_flags (patient_id, type, label) VALUES (v_id, 'FALL', 'Fall risk');
        END IF;
        IF v_status = 'adult' AND i % 2 = 0 THEN
            INSERT INTO medical_histories (patient_id, type, condition_name, since, notes, recorded_by_id)
            VALUES (v_id, 'CHRONIC_CONDITION', (ARRAY['Hypertension','Type 2 diabetes','Bronchial asthma','High cholesterol'])[1 + (i / 2) % 4],
                    (2005 + i % 15)::text, 'Takes medicine daily', v_doctor_user);
        ELSIF i % 7 = 0 THEN
            INSERT INTO medical_histories (patient_id, type, condition_name, notes, recorded_by_id)
            VALUES (v_id, 'FAMILY_HISTORY', 'Hypertension', 'Father', v_doctor_user);
        END IF;
    END LOOP;

    -- ------------------------------------------------------------ Stays: 51 patients in a bed now, 42 who already went home
    k := 0;
    FOR r IN SELECT dept, max(n)::int AS beds, (array_position(ARRAY['MED','SUR','PED','OBG','CAR','PUL','ICU'], dept)) AS place FROM s_bed GROUP BY dept ORDER BY 3 LOOP
        v_status := CASE r.dept WHEN 'PED' THEN 'child' WHEN 'OBG' THEN 'mother' ELSE 'adult' END;
        v_count := CASE r.dept WHEN 'MED' THEN 13 WHEN 'SUR' THEN 11 WHEN 'PED' THEN 9 WHEN 'ICU' THEN 6 ELSE 4 END;
        FOR i IN 1 .. v_count + 6 LOOP
            k := k + 1;
            -- Children and mothers have their own lists. Adults are taken in order, one stay each.
            INSERT INTO s_stay
            SELECT k, r.dept, p.patient_id, b.bed_id, b.ward_id, (r.place - 1) * 2 + 1 + i % 2, i % 2,
                   CASE WHEN i <= v_count THEN v_now - make_interval(days => i % 5, hours => 5 + (i * 7) % 12)
                        ELSE (v_today - (12 + (i - v_count) * 21 + r.place))::timestamp + time '09:30' END,
                   CASE WHEN i > v_count THEN (v_today - (12 + (i - v_count) * 21 + r.place) + 3)::timestamp + time '14:00' END
              FROM (SELECT patient_id FROM s_patient WHERE pool = v_status AND patient_id NOT IN (SELECT patient_id FROM s_stay) ORDER BY n LIMIT 1) p,
                   -- Patients who are here now are spread over the rooms, and the last two beds of the ward stay free.
                   (SELECT bed_id, ward_id FROM s_bed WHERE dept = r.dept AND (i > v_count OR n <= r.beds - 2) ORDER BY n % 3, n
                    LIMIT 1 OFFSET CASE WHEN i <= v_count THEN i - 1 ELSE i - v_count - 1 END) b;
        END LOOP;
    END LOOP;

    FOR s IN SELECT t.*, d.profile_id AS doctor_id, d.user_id AS doctor_user, dep.id AS department_id
               FROM s_stay t JOIN s_staff d ON d.kind = 'doctor' AND d.n = t.doctor JOIN departments dep ON dep.code = t.dept ORDER BY t.n
    LOOP
        v_case := c_cases->s.dept->s.variant;
        v := v_case->'vital';
        v_until := COALESCE(s.ended, v_now);
        v_status := CASE WHEN s.ended IS NULL THEN 'ACTIVE' ELSE 'COMPLETED' END;

        -- The doctor asks for the admission, then the admission staff gives a bed.
        INSERT INTO admission_requests (patient_id, requesting_doctor_id, department_id, reason, priority, status, requested_at, decided_at, decided_by_id,
                                        provisional_diagnosis, requested_ward_id, level_of_care, created_by, created_at)
        VALUES (s.patient_id, s.doctor_id, s.department_id, v_case->>'reason', CASE WHEN s.dept = 'ICU' THEN 'URGENT' ELSE 'NORMAL' END, 'FULFILLED',
                s.started - interval '90 minutes', s.started, v_admitter, v_case->>'diagnosis', s.ward_id,
                CASE WHEN s.dept = 'ICU' THEN 'INTENSIVE_CARE' ELSE 'GENERAL' END, s.doctor_user, s.started - interval '90 minutes') RETURNING id INTO v_order;
        INSERT INTO admissions (admission_no, patient_id, admission_request_id, attending_doctor_id, bed_id, ward_id, department_id, status, type, reason,
                                provisional_diagnosis, admitted_at, discharged_at, discharge_reason, discharge_authorized_by_id, created_by, created_at)
        VALUES ('ADM-NEW-' || s.n, s.patient_id, v_order, s.doctor_id, s.bed_id, s.ward_id, s.department_id,
                CASE WHEN s.ended IS NULL THEN 'ADMITTED' ELSE 'DISCHARGED' END, CASE WHEN s.n % 3 = 0 THEN 'ELECTIVE' ELSE 'EMERGENCY' END,
                v_case->>'reason', v_case->>'diagnosis', s.started, s.ended, CASE WHEN s.ended IS NOT NULL THEN 'Recovered' END,
                CASE WHEN s.ended IS NOT NULL THEN v_admitter END, v_admitter, s.started) RETURNING id INTO v_id;
        UPDATE admissions SET admission_no = 'ADM-' || extract(year FROM s.started)::int || '-' || lpad(v_id::text, 5, '0') WHERE id = v_id;
        INSERT INTO bed_assignments (admission_id, bed_id, started_at, ended_at, reason, assigned_by_id)
        VALUES (v_id, s.bed_id, s.started, s.ended, 'Initial bed', v_admitter);

        -- Two nurses for each shift, so every day of the week has one. Every tenth stay has no night nurse yet.
        INSERT INTO nurse_assignments (nurse_profile_id, admission_id, assigned_by_id, shift, assigned_at, ended_at, active, starts_on, created_by)
        SELECT profile_id, v_id, v_supervisor, (ARRAY['AM','PM','NT'])[1 + ((n - 1) % 6) / 2], s.started + interval '20 minutes', s.ended, s.ended IS NULL,
               s.started::date, v_supervisor
          FROM s_staff WHERE kind = 'nurse' AND dept = s.dept AND NOT (s.ended IS NULL AND s.n % 10 = 0 AND (n - 1) % 6 >= 4);

        INSERT INTO treatment_plans (admission_id, version, diagnosis, goals, instructions, expected_duration, review_date, change_note, status, doctor_profile_id, created_by, created_at, updated_at)
        VALUES (v_id, 1, v_case->>'diagnosis', v_case->>'goals', v_case->>'plan', '3 to 5 days',
                CASE WHEN s.ended IS NULL THEN v_today + 1 ELSE s.ended::date END, 'Initial plan', v_status, s.doctor_id, s.doctor_user, s.started, s.started);

        -- Medicine: the order in the plan, the prescription, and every dose that was due up to half an hour ago.
        FOR m IN SELECT * FROM jsonb_array_elements(v_case->'meds') LOOP
            INSERT INTO treatment_plan_items (admission_id, category, description, instructions, frequency, start_date, end_date, responsible, status, created_by)
            VALUES (v_id, 'MEDICATION', concat_ws(' ', m->>0, m->>1, m->>2, m->>3), m->>6, m->>4, s.started::date, s.ended::date, 'Nursing', v_status, s.doctor_user);
            INSERT INTO medication_orders (admission_id, medication_name, dose, unit, route, frequency, start_date, end_date, instructions, prescribing_doctor_id, status, created_by, created_at, updated_at)
            VALUES (v_id, m->>0, m->>1, m->>2, m->>3, m->>4, s.started::date, s.ended::date, m->>6, s.doctor_id,
                    CASE WHEN s.ended IS NULL THEN 'ACTIVE' ELSE 'DISCONTINUED' END, s.doctor_user, s.started, s.started) RETURNING id INTO v_order;
            INSERT INTO medication_order_times (medication_order_id, scheduled_time) SELECT v_order, make_time(h::int, 0, 0) FROM jsonb_array_elements_text(m->5) h;
            FOR v_time IN SELECT d + make_interval(hours => h::int) FROM generate_series(s.started::date::timestamp, v_until, interval '1 day') d, jsonb_array_elements_text(m->5) h
                           WHERE d + make_interval(hours => h::int) BETWEEN s.started AND v_until - interval '30 minutes' ORDER BY 1
            LOOP
                v_shift := CASE WHEN extract(hour FROM v_time) BETWEEN 6 AND 13 THEN 'AM' WHEN extract(hour FROM v_time) BETWEEN 14 AND 21 THEN 'PM' ELSE 'NT' END;
                v_day := (v_time - interval '6 hours')::date;
                SELECT user_id INTO v_user FROM s_staff WHERE kind = 'nurse' AND dept = s.dept AND (n - 1) % 6 =
                       2 * (array_position(ARRAY['AM','PM','NT'], v_shift) - 1) + CASE WHEN extract(isodow FROM v_day) > 5 THEN 1 ELSE 0 END;
                v_no := CASE WHEN (s.n + extract(day FROM v_time)::int + extract(hour FROM v_time)::int) % 29 = 0 THEN 'REFUSED' ELSE 'GIVEN' END;
                INSERT INTO medication_administrations (medication_order_id, dose_date, scheduled_time, status, administered_at, notes, administered_by_id, created_by)
                VALUES (v_order, v_time::date, v_time::time, v_no, v_time + interval '8 minutes', CASE WHEN v_no = 'REFUSED' THEN 'Patient felt nauseous. The doctor was told' END, v_user, v_user);
                INSERT INTO care_activities (admission_id, performed_at, activity, notes, status, performed_by_id)
                VALUES (v_id, v_time + interval '8 minutes', 'Medication ' || CASE WHEN v_no = 'REFUSED' THEN 'refused' ELSE 'administered' END || ': ' || concat_ws(' ', m->>0, m->>1, m->>2),
                        CASE WHEN v_no = 'REFUSED' THEN 'Patient felt nauseous. The doctor was told' END, CASE WHEN v_no = 'REFUSED' THEN 'REFUSED' ELSE 'COMPLETED' END, v_user);
            END LOOP;
        END LOOP;

        -- Orders. What nurses carry out (monitoring, nursing care, activity) also becomes a nursing task with its times.
        FOR o IN SELECT * FROM jsonb_array_elements('[["MONITORING","Vital signs","Every 4 hours","Nursing","Report oxygen saturation below 94%"]]'::jsonb || (v_case->'orders')) LOOP
            v_hours := CASE o->>2 WHEN 'Once' THEN NULL WHEN 'Daily' THEN 24 WHEN 'Every shift' THEN 8 ELSE substring(o->>2 FROM '\d+')::int END;
            INSERT INTO treatment_plan_items (admission_id, category, description, instructions, frequency, start_date, end_date, responsible, status, created_by)
            VALUES (v_id, o->>0, o->>1, o->>4, o->>2, s.started::date, s.ended::date, o->>3,
                    CASE WHEN o->>2 = 'Once' AND s.started < v_now - interval '1 day' THEN 'COMPLETED' ELSE v_status END, s.doctor_user) RETURNING id INTO v_item;
            CONTINUE WHEN o->>0 NOT IN ('MONITORING','NURSING_CARE','ACTIVITY');

            INSERT INTO nursing_tasks (admission_id, treatment_plan_item_id, task, due_at, frequency, repeat_hours, ends_on, priority, status, notes, created_by, created_at)
            VALUES (v_id, v_item, o->>1, s.started, o->>2, v_hours, s.ended::date, CASE WHEN s.dept = 'ICU' THEN 'HIGH' ELSE 'ROUTINE' END, v_status, o->>4, s.doctor_user, s.started)
            RETURNING id INTO v_task;
            v_due := date_trunc('hour', s.started) + interval '1 hour';
            WHILE v_due <= v_until LOOP
                v_shift := CASE WHEN extract(hour FROM v_due) BETWEEN 6 AND 13 THEN 'AM' WHEN extract(hour FROM v_due) BETWEEN 14 AND 21 THEN 'PM' ELSE 'NT' END;
                v_day := (v_due - interval '6 hours')::date;
                SELECT user_id INTO v_user FROM s_staff WHERE kind = 'nurse' AND dept = s.dept AND (n - 1) % 6 =
                       2 * (array_position(ARRAY['AM','PM','NT'], v_shift) - 1) + CASE WHEN extract(isodow FROM v_day) > 5 THEN 1 ELSE 0 END;
                IF s.ended IS NULL AND v_due > v_now - make_interval(hours => v_hours) AND s.n % 4 = 0 THEN
                    EXIT;  -- The latest time of some patients is still to be done, so there is late work to try.
                END IF;
                v_time := LEAST(v_due + interval '10 minutes', v_now);
                INSERT INTO nursing_task_records (nursing_task_id, due_at, done, performed_at, recorded_at, recorded_by_id, created_by)
                VALUES (v_task, v_due, true, v_time, v_time, v_user, v_user);
                IF o->>1 = 'Vital signs' THEN
                    -- Readings start as in the case and get closer to normal during the stay.
                    v_better := LEAST(1, extract(epoch FROM v_due - s.started) / 259200.0);
                    INSERT INTO vital_signs (admission_id, recorded_at, systolic, diastolic, heart_rate, respiratory_rate, temperature, spo2, pain_score, weight_kg, recorded_by_id, created_by)
                    VALUES (v_id, v_time, round((v->>0)::int + (118 - (v->>0)::int) * v_better + (s.n + extract(hour FROM v_due)::int) % 5 - 2),
                            round((v->>1)::int + (76 - (v->>1)::int) * v_better), round((v->>2)::int + ((CASE WHEN s.dept = 'PED' THEN 96 ELSE 78 END) - (v->>2)::int) * v_better + (s.n + extract(hour FROM v_due)::int) % 3),
                            round((v->>3)::int + ((CASE WHEN s.dept = 'PED' THEN 22 ELSE 17 END) - (v->>3)::int) * v_better), round((v->>4)::numeric + (36.7 - (v->>4)::numeric) * v_better, 1),
                            LEAST(99, round((v->>5)::int + (98 - (v->>5)::int) * v_better)), GREATEST(0, round((v->>6)::int * (1 - v_better))),
                            CASE WHEN v_due < s.started + interval '1 hour' THEN CASE s.dept WHEN 'PED' THEN 12 + s.n % 15 ELSE 50 + s.n % 30 END END, v_user, v_user);
                END IF;
                INSERT INTO care_activities (admission_id, performed_at, activity, status, performed_by_id)
                VALUES (v_id, v_time, CASE WHEN o->>1 = 'Vital signs' THEN 'Vital signs recorded' ELSE o->>1 END, 'COMPLETED', v_user);
                v_due := v_due + make_interval(hours => v_hours);
            END LOOP;
            UPDATE nursing_tasks SET due_at = v_due WHERE id = v_task;
        END LOOP;

        -- A task the supervisor added by hand.
        IF s.ended IS NULL AND s.n % 3 = 0 THEN
            INSERT INTO nursing_tasks (admission_id, task, due_at, frequency, priority, notes, created_by)
            VALUES (v_id, 'Teach the family about home care', date_trunc('hour', v_now) + make_interval(hours => 2 + s.n % 20), 'Once', 'ROUTINE', 'Use simple words and let them repeat it', v_supervisor);
        END IF;

        INSERT INTO nursing_care_plans (admission_id, care_need, goal, intervention, frequency, assigned_to, start_date, review_date, status, created_by)
        VALUES (v_id, v_case->>'need', v_case->>'goals', v_case->'orders'->2->>1, v_case->'orders'->2->>2, 'Assigned nurse', s.started::date,
                CASE WHEN s.ended IS NULL THEN v_today + 1 ELSE s.ended::date END, v_status, v_supervisor);

        INSERT INTO clinical_records (patient_id, admission_id, type, note, recorded_at, author_id)
        SELECT s.patient_id, v_id, 'PROGRESS_NOTE',
               CASE WHEN d = 0 THEN 'Admitted for: ' || (v_case->>'reason') || '. Impression: ' || (v_case->>'diagnosis') || '.'
                    WHEN d = 1 THEN 'Day 2. Feels a little better. Continue the plan.' ELSE 'Day ' || d + 1 || '. Improving. Vital signs are more stable.' END,
               CASE WHEN d = 0 THEN s.started + interval '30 minutes' ELSE (s.started::date + d)::timestamp + time '08:30' END, s.doctor_user
          FROM generate_series(0, 4) d
         WHERE CASE WHEN d = 0 THEN s.started + interval '30 minutes' ELSE (s.started::date + d)::timestamp + time '08:30' END < v_until;

        IF s.ended IS NOT NULL THEN
            INSERT INTO discharges (admission_id, requesting_doctor_id, requested_by_id, requested_at, diagnosis, instructions, follow_up, medication_instructions, discharge_date,
                                    status, summary_done, reconciliation_done, instructions_done, follow_up_done, clearance_done, approved_by_id, approved_at)
            VALUES (v_id, s.doctor_id, s.doctor_user, s.ended - interval '4 hours', v_case->>'final', 'Rest at home and drink plenty of fluids. Come back if the symptoms return.',
                    'Clinic visit in 1 week', 'Take the medicine as written on the prescription', s.ended::date, 'COMPLETED', true, true, true, true, true, v_admitter, s.ended);
        ELSIF s.n % 9 = 4 THEN
            -- Waiting for the admission staff to approve.
            INSERT INTO discharges (admission_id, requesting_doctor_id, requested_by_id, requested_at, diagnosis, instructions, follow_up, medication_instructions, discharge_date, summary_done)
            VALUES (v_id, s.doctor_id, s.doctor_user, v_now - interval '2 hours', v_case->>'final', 'Rest at home. Come back if the symptoms return.',
                    'Clinic visit in 1 week', 'Take the medicine as written on the prescription', v_today, true);
        END IF;

        -- Some patients have an alert: new, being looked at, or solved.
        IF s.ended IS NULL AND s.n % 6 = 1 THEN
            SELECT user_id INTO v_user FROM s_staff WHERE kind = 'nurse' AND dept = s.dept ORDER BY n LIMIT 1;
            v_status := (ARRAY['NEW','UNDER_REVIEW','RESOLVED'])[1 + (s.n / 6) % 3];
            INSERT INTO patient_alerts (admission_id, category, description, symptoms, vitals, actions_taken, urgent, status, reported_at, reported_by_id, responsible_doctor_id)
            VALUES (v_id, 'CHANGE_IN_CONDITION', 'Patient feels dizzy when standing', 'Dizziness, pale skin', 'BP 98/60, HR 102', 'Helped back to bed. Side rails up', s.n % 12 = 1, v_status,
                    v_now - interval '3 hours', v_user, s.doctor_id) RETURNING id INTO v_order;
            INSERT INTO patient_alert_events (alert_id, event_at, status, description, performed_by_id) VALUES (v_order, v_now - interval '3 hours', 'NEW', 'Reported', v_user);
            IF v_status <> 'NEW' THEN
                INSERT INTO patient_alert_events (alert_id, event_at, status, description, performed_by_id)
                VALUES (v_order, v_now - interval '170 minutes', 'ACKNOWLEDGED', 'Acknowledged', s.doctor_user),
                       (v_order, v_now - interval '150 minutes', 'UNDER_REVIEW', 'Check the blood pressure again in 30 minutes', s.doctor_user);
            END IF;
            IF v_status = 'RESOLVED' THEN
                INSERT INTO patient_alert_events (alert_id, event_at, status, description, performed_by_id)
                VALUES (v_order, v_now - interval '80 minutes', 'RESOLVED', 'Blood pressure is back to normal', s.doctor_user);
            END IF;
        END IF;
    END LOOP;

    -- ------------------------------------------------------------------------- Requests still waiting for a bed, or cancelled
    k := 0;
    FOR r IN SELECT patient_id FROM s_patient WHERE pool = 'adult' AND patient_id NOT IN (SELECT patient_id FROM s_stay WHERE ended IS NULL) ORDER BY n DESC LIMIT 8 LOOP
        k := k + 1;
        SELECT d.profile_id, d.user_id, dep.id, b.ward_id, d.dept INTO v_doctor, v_doctor_user, v_id, v_ward, v_name
          FROM s_staff d JOIN departments dep ON dep.code = d.dept JOIN s_bed b ON b.dept = d.dept AND b.n = 1
         WHERE d.kind = 'doctor' AND d.n = (ARRAY[1,3,9,11,2,4,10,12])[k];
        INSERT INTO admission_requests (patient_id, requesting_doctor_id, department_id, reason, priority, status, requested_at, provisional_diagnosis, requested_ward_id, level_of_care,
                                        decided_at, decided_by_id, cancel_reason, created_by)
        VALUES (r.patient_id, v_doctor, v_id, c_cases->v_name->(k % 2)->>'reason', (ARRAY['NORMAL','HIGH','URGENT'])[1 + k % 3], CASE WHEN k > 6 THEN 'CANCELLED' ELSE 'REQUESTED' END,
                v_now - make_interval(hours => k * 2), c_cases->v_name->(k % 2)->>'diagnosis', v_ward, 'GENERAL',
                CASE WHEN k > 6 THEN v_now - interval '1 hour' END, CASE WHEN k > 6 THEN v_doctor_user END, CASE WHEN k > 6 THEN 'Patient chose to be treated at home' END, v_doctor_user);
    END LOOP;

    -- --------------------------------------------------------------- Appointments: 30 days back and 45 days ahead
    k := 0;
    FOR r IN SELECT d.n, d.profile_id, d.user_id, d.dept, day::date AS day FROM s_staff d, generate_series(v_today - 30, v_today + 45, interval '1 day') day
              WHERE d.kind = 'doctor' AND extract(isodow FROM day)::int = ANY (CASE WHEN d.n % 2 = 1 THEN ARRAY[1,3,5] ELSE ARRAY[2,4,6] END) ORDER BY day, d.n
    LOOP
        FOR i IN 0 .. CASE WHEN r.day BETWEEN v_today AND v_today + 14 THEN 2 ELSE 1 END LOOP
            k := k + 1;
            v_slot := (CASE WHEN r.n % 2 = 1 THEN time '08:00' ELSE time '13:00' END) + make_interval(mins => 30 * (i * 2 + k % 2));
            v_time := r.day + v_slot;
            v_status := CASE WHEN k % 11 = 0 THEN 'CANCELLED'
                             WHEN r.day < v_today THEN CASE WHEN k % 13 = 0 THEN 'NO_SHOW' ELSE 'COMPLETED' END
                             WHEN r.day = v_today THEN CASE WHEN v_time < v_now - interval '1 hour' THEN 'COMPLETED' WHEN v_time < v_now THEN 'CHECKED_IN' ELSE 'CONFIRMED' END
                             WHEN k % 5 = 0 THEN 'PENDING' ELSE 'CONFIRMED' END;
            INSERT INTO appointment_number_sequences (year) VALUES (extract(year FROM r.day)::int) ON CONFLICT (year) DO NOTHING;
            UPDATE appointment_number_sequences SET next_value = next_value + 1 WHERE year = extract(year FROM r.day)::int
            RETURNING 'APT-' || year || '-' || lpad((next_value - 1)::text, 5, '0') INTO v_no;
            IF r.day > v_today AND k % 7 = 0 THEN
                -- Booked on the website by someone the front desk still has to match with a patient.
                INSERT INTO appointments (appointment_no, guest_first_name, guest_last_name, guest_phone, guest_email, guest_birth_date, guest_sex, guest_visited_before, doctor_profile_id,
                                          appointment_date, appointment_time, duration_minutes, type, reason, status, source, created_at)
                VALUES (v_no, c_female[1 + k % 30], c_last[1 + (k * 3) % 41], '0919000' || lpad((k % 10000)::text, 4, '0'), 'guest' || k || '@example.com', v_today - 9000 - k * 9, 'FEMALE', 'NO',
                        r.profile_id, r.day, v_slot, 30, 'CONSULTATION', 'First check-up', 'PENDING', 'ONLINE', v_now - interval '1 day');
            ELSE
                INSERT INTO appointments (appointment_no, patient_id, doctor_profile_id, appointment_date, appointment_time, duration_minutes, type, reason, status, source,
                                          cancellation_reason, cancelled_at, cancelled_by_id, created_by, created_at)
                SELECT v_no, patient_id, r.profile_id, r.day, v_slot, 30, (ARRAY['CONSULTATION','FOLLOW_UP','CONSULTATION'])[1 + k % 3],
                       (ARRAY['Check-up','Follow-up after treatment','Review of laboratory results','Medicine refill'])[1 + k % 4], v_status, 'FRONT_DESK',
                       CASE WHEN v_status = 'CANCELLED' THEN 'PATIENT_REQUEST' END, CASE WHEN v_status = 'CANCELLED' THEN LEAST(v_now, v_time - interval '1 day') END,
                       CASE WHEN v_status = 'CANCELLED' THEN v_desk END, v_desk, LEAST(v_now, v_time - interval '5 days')
                  FROM s_patient
                 WHERE pool = CASE r.dept WHEN 'PED' THEN 'child' WHEN 'OBG' THEN 'mother' ELSE 'adult' END
                   AND n = 1 + (k * 7) % (CASE WHEN r.dept IN ('PED','OBG') THEN 20 ELSE 80 END);
            END IF;
        END LOOP;
    END LOOP;

    -- ------------------------------------------------------------------------------------------------- Leave and cover
    FOR r IN SELECT * FROM (VALUES
        ('nurse', 1, 'LEAVE', 9, 11, 'REQUESTED', 'Family event', NULL),       ('nurse', 9, 'LEAVE', 14, 16, 'REQUESTED', 'Travel to the province', NULL),
        ('doctor', 5, 'LEAVE', 20, 24, 'REQUESTED', 'Medical conference', NULL), ('nurse', 13, 'LEAVE', 3, 6, 'ACTIVE', 'Vacation', NULL),
        ('nurse', 25, 'EMERGENCY', 0, 1, 'ACTIVE', 'Fever', NULL),              ('doctor', 1, 'LEAVE', 7, 11, 'ACTIVE', 'Vacation', NULL),
        ('nurse', 20, 'LEAVE', -12, -10, 'ACTIVE', 'Personal matter', NULL),    ('nurse', 31, 'LEAVE', 5, 6, 'DECLINED', 'Personal matter', 'Two nurses of this ward are already away')
        ) x(kind, n, type, first_day, last_day, status, note, answer)
    LOOP
        INSERT INTO staff_absences (employee_id, type, first_day, last_day, note, status, decline_reason, created_by, created_at, updated_at)
        SELECT employee_id, r.type, v_today + r.first_day, v_today + r.last_day, r.note, r.status, r.answer, user_id, v_now, v_now
          FROM s_staff WHERE kind = r.kind AND n = r.n;
    END LOOP;
    -- Nurse 13 is away. The other morning nurse of the ward covers the first of their patients; the rest still needs someone.
    INSERT INTO nurse_covers (admission_id, assignment_id, nurse_profile_id, cover_date, shift, absence_id, active, created_by, created_at, updated_at)
    SELECT a.admission_id, a.id, other.profile_id, day::date, a.shift, ab.id, true, v_supervisor, v_now, v_now
      FROM s_staff away
      JOIN staff_absences ab ON ab.employee_id = away.employee_id AND ab.status = 'ACTIVE'
      JOIN s_staff other ON other.kind = 'nurse' AND other.n = 14
      JOIN LATERAL (SELECT * FROM nurse_assignments x WHERE x.nurse_profile_id = away.profile_id AND x.active ORDER BY x.id LIMIT 3) a ON true
      CROSS JOIN generate_series(ab.first_day, ab.last_day, interval '1 day') day
     WHERE away.kind = 'nurse' AND away.n = 13 AND extract(isodow FROM day) IN (1, 2);

    INSERT INTO seed_history (seeder, created_at) VALUES ('SAMPLE_HOSPITAL', v_now);
    DROP TABLE s_staff, s_bed, s_patient, s_stay;
    RAISE NOTICE 'The sample hospital was added.';
END
$sample$;
