package reivajh06.shiftshaper.manager;

import io.javalin.config.JavalinConfig;
import io.javalin.http.staticfiles.Location;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;
import reivajh06.shiftshaper.infrastructure.http.EndpointHandler;
import reivajh06.shiftshaper.infrastructure.http.EndpointOperator;
import reivajh06.shiftshaper.infrastructure.javalin.JavalinApi;
import reivajh06.shiftshaper.infrastructure.javalin.JavalinEndpointContext;
import reivajh06.shiftshaper.manager.operators.delete.DeleteDepartmentOperator;
import reivajh06.shiftshaper.manager.operators.delete.DeleteEmployeeOperator;
import reivajh06.shiftshaper.manager.operators.delete.DeleteRoleOperator;
import reivajh06.shiftshaper.manager.operators.delete.DeleteTemplateOperator;
import reivajh06.shiftshaper.manager.operators.get.*;
import reivajh06.shiftshaper.manager.operators.post.*;

import java.time.Clock;

public class ManagementApi extends JavalinApi {

	public static final int DEFAULT_PORT = 6363;

	private final AssistanceTolerance tolerance;
	private final ManagementDatabase managementDatabase;
	private final EventBroker eventBroker;
	private final Clock clock;

	public ManagementApi(ManagementDatabase managementDatabase, EventBroker eventBroker, AssistanceTolerance tolerance) {
		super();
		this.managementDatabase = managementDatabase;
		this.eventBroker = eventBroker;
		this.tolerance = tolerance;
		clock = Clock.systemDefaultZone();
	}

	public ManagementApi(int port, ManagementDatabase managementDatabase, EventBroker eventBroker, AssistanceTolerance tolerance) {
		super(port);
		this.managementDatabase = managementDatabase;
		this.eventBroker = eventBroker;
		this.tolerance = tolerance;
		clock = Clock.systemDefaultZone();
	}

	@Override
	protected void configureEndpoints(JavalinConfig config) {
		config.staticFiles.add("/web", Location.CLASSPATH);

		configurePostEndpoints(config);
		configureGetEndpoints(config);
		configureDeleteEndpoints(config);
	}

	private void configureDeleteEndpoints(JavalinConfig config) {
		config.routes.delete("/api/management/employee/{employee_id}", c -> EndpointHandler.of(new DeleteEmployeeOperator(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.delete("/api/management/role/{role_name}", c -> EndpointHandler.of(new DeleteRoleOperator(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.delete("/api/management/department/{department_name}", c -> EndpointHandler.of(new DeleteDepartmentOperator(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.delete("/api/management/template/{template_name}", c -> EndpointHandler.of(new DeleteTemplateOperator(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
	}

	private void configureGetEndpoints(JavalinConfig config) {
		config.routes.get("/api/management/employees", c -> EndpointHandler.of(new GetEmployeesOperator(managementDatabase)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/roles", c -> EndpointHandler.of(new GetRolesOperator(managementDatabase)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/departments", c -> EndpointHandler.of(new GetDepartmentsOperator(managementDatabase)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/tolerance", c -> EndpointHandler.of(new GetAssistanceToleranceOperator(tolerance)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/employee/clock_in/{employee_id}", c -> EndpointHandler.of(new GetEmployeeAssistanceOperator(managementDatabase)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/employees/status", c -> EndpointHandler.of(new GetEmployeesStatusOperator(managementDatabase, tolerance)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/templates", c -> EndpointHandler.of(new GetTemplatesOperator(managementDatabase)).handle(JavalinEndpointContext.of(c)));
	}

	private void configurePostEndpoints(JavalinConfig config) {
		config.routes.post("/api/management/role/{role_name}", c -> EndpointHandler.of(new CreateRoleOperator(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/department/{department_name}", c -> EndpointHandler.of(new CreateDepartmentOperator(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/employee/clock_in/{employee_id}", c -> EndpointHandler.of(new RegisterClockInOperator(managementDatabase, eventBroker, clock)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/employee/{account_id}", c -> EndpointHandler.of(new AssignEmployeeOperator(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/tolerance", c -> EndpointHandler.of(new ModifyAssistanceToleranceOperator(tolerance, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/template", c -> EndpointHandler.of(new RegisterTemplateOperator(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
	}

	@Override
	protected int defaultPort() {
		return DEFAULT_PORT;
	}
}
