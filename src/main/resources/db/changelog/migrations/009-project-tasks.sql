--liquibase formatted sql
--changeset timecontour:009-project-tasks dbms:postgresql splitStatements:false
-- Run on a restored copy first. Every step, including archival, is transactional.
LOCK TABLE projects,departments,project_members,work_items,department_tasks,work_reports,
 work_dependencies,department_task_works,risk_decisions,audit_logs IN ACCESS EXCLUSIVE MODE;
CREATE SCHEMA time_contour_archive;
REVOKE ALL ON SCHEMA time_contour_archive FROM PUBLIC;
CREATE TABLE time_contour_archive.members AS TABLE project_members;
CREATE TABLE time_contour_archive.departments AS TABLE departments;

CREATE TABLE time_contour_archive.department_task_ids AS
 SELECT t.id old_id, CASE WHEN w.id IS NULL THEN t.id ELSE md5('department_task:'||t.id)::uuid END new_id
 FROM department_tasks t LEFT JOIN work_items w ON w.id=t.id;
ALTER TABLE time_contour_archive.department_task_ids ADD PRIMARY KEY(old_id), ADD UNIQUE(new_id);

ALTER TABLE user_roles ADD CHECK(role_name IN ('ADMIN','USER'));
ALTER TABLE projects ADD CHECK(plan_end_date>=plan_start_date), ADD ai_usage_day date, ADD ai_used integer NOT NULL DEFAULT 0 CHECK(ai_used>=0),
 ADD ai_daily_limit integer NOT NULL DEFAULT 100 CHECK(ai_daily_limit>=0);
ALTER TABLE departments ADD kind varchar(24) NOT NULL DEFAULT 'OTHER' CHECK(kind IN ('OTHER','CONSTRUCTION')),
 ADD UNIQUE(project_id,id);
INSERT INTO departments(id,project_id,code,name,kind)
 SELECT gen_random_uuid(),p.id,'CONSTRUCTION','Строительное производство','CONSTRUCTION'
 FROM projects p WHERE EXISTS(SELECT FROM work_items WHERE project_id=p.id)
 OR EXISTS(SELECT FROM project_members WHERE project_id=p.id AND role IN ('FOREMAN','BRIGADIER'));

ALTER TABLE project_members ADD supervisor_member_id uuid, ADD UNIQUE(project_id,id),
 ADD FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE,
 ADD FOREIGN KEY(project_id,department_id) REFERENCES departments(project_id,id),
 ADD FOREIGN KEY(project_id,supervisor_member_id) REFERENCES project_members(project_id,id),
 ADD CHECK(supervisor_member_id<>id),
 ADD CHECK(role IN ('PROJECT_MANAGER','FOREMAN','BRIGADIER','WORKER','DEPARTMENT_HEAD','DEPARTMENT_MEMBER'));
CREATE UNIQUE INDEX one_manager ON project_members(project_id) WHERE role='PROJECT_MANAGER';
CREATE INDEX member_unit ON project_members(project_id,department_id);
CREATE INDEX member_user ON project_members(user_id,project_id);
CREATE INDEX member_parent ON project_members(project_id,supervisor_member_id);
UPDATE project_members m SET department_id=d.id FROM departments d
 WHERE m.project_id=d.project_id AND d.kind='CONSTRUCTION' AND m.role IN ('FOREMAN','BRIGADIER')
 AND m.department_id IS NULL;
ALTER TABLE project_members ADD CHECK(role='PROJECT_MANAGER' OR department_id IS NOT NULL);
-- Ambiguous or missing parents stay explicitly unassigned. Never guess a reporting line.
WITH candidates AS (
 SELECT m.id,(array_agg(s.id))[1] AS parent FROM project_members m JOIN project_members s
 ON s.project_id=m.project_id AND ((s.role='PROJECT_MANAGER' AND m.role IN ('FOREMAN','DEPARTMENT_HEAD'))
 OR (s.department_id=m.department_id AND ((s.role='FOREMAN' AND m.role='BRIGADIER')
 OR (s.role='DEPARTMENT_HEAD' AND m.role='DEPARTMENT_MEMBER'))))
 GROUP BY m.id HAVING count(*)=1
)
UPDATE project_members m SET supervisor_member_id=c.parent FROM candidates c WHERE m.id=c.id;

CREATE TABLE tasks (
 id uuid PRIMARY KEY, project_id uuid NOT NULL REFERENCES projects, department_id uuid NOT NULL,
 assignee_member_id uuid, code varchar(40) NOT NULL,title varchar(220) NOT NULL,description text,
 status varchar(32) NOT NULL, planned_start date, planned_end date NOT NULL,expected_completion_date date,
 actual_start date,actual_end date, progress numeric(5,2) NOT NULL DEFAULT 0 CHECK(progress BETWEEN 0 AND 100),
 blocked_reason text,version bigint NOT NULL DEFAULT 0,created_at timestamptz NOT NULL,updated_at timestamptz NOT NULL,
 planned_volume numeric(14,3),completed_volume numeric(14,3),unit varchar(24),location varchar(180),review_comment varchar(1000),
 ai_status varchar(24) NOT NULL DEFAULT 'PENDING' CHECK(ai_status IN ('PENDING','PROCESSING','ANALYZED','RETRY','FAILED')),
 ai_input_hash varchar(64),ai_analyzed_at timestamptz,ai_attempts integer NOT NULL DEFAULT 0 CHECK(ai_attempts>=0),
 ai_next_attempt_at timestamptz,ai_lease_until timestamptz,ai_claim_token uuid,ai_last_error text,
 UNIQUE(project_id,code), UNIQUE(project_id,id),
 CHECK(actual_start IS NULL OR actual_end IS NULL OR actual_end>=actual_start),
 CHECK(planned_start IS NULL OR planned_end>=planned_start),
 CHECK((planned_volume IS NULL AND completed_volume IS NULL AND unit IS NULL)
 OR (planned_volume IS NOT NULL AND planned_volume>0 AND completed_volume IS NOT NULL
 AND completed_volume BETWEEN 0 AND planned_volume AND unit IS NOT NULL AND planned_start IS NOT NULL)),
 FOREIGN KEY(project_id,department_id) REFERENCES departments(project_id,id),
 FOREIGN KEY(project_id,assignee_member_id) REFERENCES project_members(project_id,id)
);
CREATE INDEX task_filter ON tasks(project_id,department_id,status,planned_end);
CREATE INDEX task_owner ON tasks(project_id,assignee_member_id);
CREATE INDEX task_queue ON tasks(project_id,ai_status,ai_next_attempt_at,ai_lease_until);
INSERT INTO tasks(id,project_id,department_id,assignee_member_id,code,title,description,status,planned_start,planned_end,
 progress,version,created_at,updated_at,planned_volume,completed_volume,unit,location,review_comment)
 SELECT w.id,w.project_id,d.id,m.id,w.code,w.title,w.description,w.status,w.plan_start_date,w.plan_end_date,
 round(w.completed_volume*100/w.planned_volume,2),w.version,w.created_at,w.updated_at,
 w.planned_volume,w.completed_volume,w.unit,w.location,w.review_comment
 FROM work_items w JOIN departments d ON d.project_id=w.project_id AND d.kind='CONSTRUCTION'
 LEFT JOIN project_members m ON m.project_id=w.project_id AND m.department_id=d.id
 AND m.user_id=coalesce(w.brigadier_user_id,w.responsible_user_id);
INSERT INTO tasks(id,project_id,department_id,assignee_member_id,code,title,description,status,planned_end,
 expected_completion_date,progress,blocked_reason,version,created_at,updated_at)
 SELECT ids.new_id,t.project_id,t.department_id,m.id,'D-'||t.id,t.title,t.description,t.status,t.due_date,
 t.expected_ready_date,CASE WHEN t.status='COMPLETED' THEN 100 ELSE 0 END,t.blocker_reason,t.version,t.created_at,t.updated_at
 FROM department_tasks t JOIN time_contour_archive.department_task_ids ids ON ids.old_id=t.id
 LEFT JOIN project_members m ON m.project_id=t.project_id
 AND m.department_id=t.department_id AND m.user_id=t.assignee_user_id;

CREATE TABLE task_comments (
 id uuid PRIMARY KEY, task_id uuid NOT NULL REFERENCES tasks,author_user_id uuid NOT NULL REFERENCES users,
 text text NOT NULL CHECK(btrim(text)<>''),created_at timestamptz NOT NULL,report_date date,
 completed_volume_delta numeric(14,3) CHECK(completed_volume_delta>0),worker_count integer CHECK(worker_count>=0),
 downtime_hours numeric(6,2) CHECK(downtime_hours>=0),downtime_reason varchar(300)
);
CREATE INDEX comment_time ON task_comments(task_id,created_at DESC);
CREATE INDEX comment_shift ON task_comments(task_id,report_date);
INSERT INTO task_comments SELECT id,work_item_id,author_user_id,
 CASE WHEN coalesce(btrim(comment),'')='' THEN 'Объём за смену '||report_date||' — '||completed_volume ELSE comment END,
 created_at,report_date,completed_volume,worker_count,downtime_hours,downtime_reason FROM work_reports;
UPDATE tasks t SET actual_start=c.started,actual_end=CASE WHEN t.completed_volume=t.planned_volume THEN c.finished END
 FROM (SELECT task_id,min(report_date) started,max(report_date) finished FROM task_comments GROUP BY task_id) c WHERE t.id=c.task_id;

CREATE TABLE task_relations (
 id uuid PRIMARY KEY,task_id uuid NOT NULL REFERENCES tasks,related_task_id uuid NOT NULL REFERENCES tasks,
 CHECK(task_id<related_task_id), UNIQUE(task_id,related_task_id)
);
CREATE INDEX relation_reverse ON task_relations(related_task_id);
WITH pairs AS (
 SELECT least(predecessor_id,successor_id) a,greatest(predecessor_id,successor_id) b FROM work_dependencies
 UNION SELECT least(new_id,work_id),greatest(new_id,work_id) FROM department_task_works
 JOIN time_contour_archive.department_task_ids ON old_id=task_id
)
INSERT INTO task_relations SELECT gen_random_uuid(),a,b FROM pairs;
DO $$
BEGIN
 IF (SELECT count(*) FROM tasks) <> (SELECT count(*) FROM work_items)+(SELECT count(*) FROM department_tasks)
 OR (SELECT count(*) FROM task_comments) <> (SELECT count(*) FROM work_reports)
 OR EXISTS (SELECT FROM work_items w JOIN tasks t ON w.id=t.id WHERE w.completed_volume<>t.completed_volume
            OR w.planned_volume<>t.planned_volume OR w.status<>t.status OR t.planned_end<>w.plan_end_date)
 OR EXISTS (SELECT FROM work_reports r JOIN task_comments c ON r.id=c.id WHERE r.author_user_id<>c.author_user_id
            OR r.report_date<>c.report_date OR r.completed_volume<>c.completed_volume_delta)
 OR EXISTS (SELECT FROM task_relations r JOIN tasks a ON a.id=r.task_id JOIN tasks b ON b.id=r.related_task_id
            WHERE a.project_id<>b.project_id)
 OR EXISTS (SELECT FROM project_members m JOIN departments d ON m.department_id=d.id
            WHERE (d.kind='CONSTRUCTION')<>(m.role IN ('BRIGADIER','FOREMAN','WORKER')))
 THEN RAISE EXCEPTION 'Invalid migration: verify task counts, departments and relations'; END IF;
END $$;

CREATE TABLE ai_risk (
 id uuid PRIMARY KEY,project_id uuid NOT NULL REFERENCES projects,task_id uuid NOT NULL,
 category varchar(40) NOT NULL,severity varchar(16) NOT NULL,title varchar(220) NOT NULL,description text NOT NULL,
 evidence jsonb NOT NULL DEFAULT '[]',potential_consequences text NOT NULL,recommendations jsonb NOT NULL DEFAULT '[]',
 related_tasks jsonb NOT NULL,status varchar(24) NOT NULL,fingerprint varchar(64) NOT NULL,
 analysis_run_id uuid NOT NULL,is_current boolean NOT NULL DEFAULT true,last_detected_at timestamptz NOT NULL,
 created_at timestamptz NOT NULL,updated_at timestamptz NOT NULL,
 FOREIGN KEY(project_id,task_id) REFERENCES tasks(project_id,id), UNIQUE(project_id,fingerprint,analysis_run_id)
);
CREATE UNIQUE INDEX current_risk ON ai_risk(project_id,fingerprint) WHERE is_current;
CREATE INDEX risk_feed ON ai_risk(project_id,is_current,last_detected_at DESC);
CREATE INDEX risk_status ON ai_risk(project_id,is_current,status);
CREATE INDEX risk_history ON ai_risk(project_id,task_id,last_detected_at DESC);
CREATE INDEX risk_related ON ai_risk USING gin(related_tasks jsonb_path_ops);
ALTER TABLE user_notifications ADD FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE;
-- Preserve the actual legacy tables and all historical fields rather than deleting records.
-- Detach only cross-schema FKs to live tables so future assignments cannot mutate the archive.
ALTER TABLE risk_decisions SET SCHEMA time_contour_archive;
ALTER TABLE audit_logs SET SCHEMA time_contour_archive;
ALTER TABLE department_task_works SET SCHEMA time_contour_archive;
ALTER TABLE department_tasks SET SCHEMA time_contour_archive;
ALTER TABLE work_dependencies SET SCHEMA time_contour_archive;
ALTER TABLE work_reports SET SCHEMA time_contour_archive;
ALTER TABLE work_items SET SCHEMA time_contour_archive;

DO $$
DECLARE fk record;
BEGIN
 FOR fk IN
   SELECT conrelid::regclass AS owner_table, conname FROM pg_constraint
   WHERE contype='f' AND connamespace='time_contour_archive'::regnamespace
   AND confrelid IN ('projects'::regclass,'departments'::regclass)
 LOOP
   EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I',fk.owner_table,fk.conname);
 END LOOP;
END $$;
