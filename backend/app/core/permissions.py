from app.core.dependencies import require_roles

# Common Role Guards
require_admin = require_roles("ADMIN")
require_hr_or_admin = require_roles("ADMIN", "HR")
require_interviewer_or_above = require_roles("ADMIN", "HR", "INTERVIEWER", "MANAGER")
require_manager_or_above = require_roles("ADMIN", "HR", "MANAGER")
