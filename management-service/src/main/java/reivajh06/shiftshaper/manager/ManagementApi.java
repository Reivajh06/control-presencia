package reivajh06.shiftshaper.manager;

import io.javalin.config.JavalinConfig;
import io.javalin.http.staticfiles.Location;
import reivajh06.shiftshaper.architecture.ports.EventBroker;
import reivajh06.shiftshaper.architecture.ports.ManagementDatabase;
import reivajh06.shiftshaper.infrastructure.http.EndpointHandler;
import reivajh06.shiftshaper.infrastructure.javalin.JavalinApi;
import reivajh06.shiftshaper.infrastructure.javalin.JavalinEndpointContext;
import reivajh06.shiftshaper.manager.operators.delete.DeleteDepartment;
import reivajh06.shiftshaper.manager.operators.delete.DeleteEmployee;
import reivajh06.shiftshaper.manager.operators.delete.DeleteRole;
import reivajh06.shiftshaper.manager.operators.get.*;
import reivajh06.shiftshaper.manager.operators.post.*;

public class ManagementApi extends JavalinApi {

	public static final int DEFAULT_PORT = 6363;

	private final AssistanceTolerance tolerance;
	private final ManagementDatabase managementDatabase;
	private final EventBroker eventBroker;

	public ManagementApi(ManagementDatabase managementDatabase, EventBroker eventBroker, AssistanceTolerance tolerance) {
		super();
		this.managementDatabase = managementDatabase;
		this.eventBroker = eventBroker;
		this.tolerance = tolerance;
	}

	public ManagementApi(int port, ManagementDatabase managementDatabase, EventBroker eventBroker, AssistanceTolerance tolerance) {
		super(port);
		this.managementDatabase = managementDatabase;
		this.eventBroker = eventBroker;
		this.tolerance = tolerance;
	}

	@Override
	protected void configureEndpoints(JavalinConfig config) {
		config.staticFiles.add("/web", Location.CLASSPATH);

		configurePostEndpoints(config);
		configureGetEndpoints(config);
		configureDeleteEndpoints(config);
	}

	private void configureDeleteEndpoints(JavalinConfig config) {
		config.routes.delete("/api/management/employee/{employee_id}", c -> EndpointHandler.of(new DeleteEmployee(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.delete("/api/management/role/{role_name}", c -> EndpointHandler.of(new DeleteRole(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.delete("/api/management/department/{department_name}", c -> EndpointHandler.of(new DeleteDepartment(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
	}

	private void configureGetEndpoints(JavalinConfig config) {
		config.routes.get("/api/management/employees", c -> EndpointHandler.of(new GetEmployees(managementDatabase)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/roles", c -> EndpointHandler.of(new GetRoles(managementDatabase)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/departments", c -> EndpointHandler.of(new GetDepartments(managementDatabase)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/tolerance", c -> EndpointHandler.of(new GetAssistanceTolerance(tolerance)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/employee/clock_in/{employee_id}", c -> EndpointHandler.of(new GetEmployeeAssistance(managementDatabase)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/employees/status", c -> EndpointHandler.of(new GetEmployeesStatus(managementDatabase, tolerance)).handle(JavalinEndpointContext.of(c)));
	}

	private void configurePostEndpoints(JavalinConfig config) {
		config.routes.post("/api/management/role/{role_name}", c -> EndpointHandler.of(new CreateRole(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/department/{department_name}", c -> EndpointHandler.of(new CreateDepartment(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/employee/clock_in/{employee_id}", c -> EndpointHandler.of(new RegisterClockIn(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/employee/{account_id}", c -> EndpointHandler.of(new AssignEmployee(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/tolerance", c -> EndpointHandler.of(new ModifyAssistanceTolerance(eventBroker, tolerance)).handle(JavalinEndpointContext.of(c)));
	}

	@Override
	protected int defaultPort() {
		return DEFAULT_PORT;
	}
}
