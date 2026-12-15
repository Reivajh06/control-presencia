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
import reivajh06.shiftshaper.manager.operators.get.GetDepartments;
import reivajh06.shiftshaper.manager.operators.get.GetEmployees;
import reivajh06.shiftshaper.manager.operators.get.GetRoles;
import reivajh06.shiftshaper.manager.operators.post.AssignEmployee;
import reivajh06.shiftshaper.manager.operators.post.CreateDepartment;
import reivajh06.shiftshaper.manager.operators.post.CreateRole;
import reivajh06.shiftshaper.manager.operators.post.RegisterClockIn;

public class ManagementApi extends JavalinApi {

	public static final int DEFAULT_PORT = 6363;

	private final ManagementDatabase managementDatabase;
	private final EventBroker eventBroker;

	public ManagementApi(ManagementDatabase managementDatabase, EventBroker eventBroker) {
		super();
		this.managementDatabase = managementDatabase;
		this.eventBroker = eventBroker;
	}

	public ManagementApi(int port, ManagementDatabase managementDatabase, EventBroker eventBroker) {
		super(port);
		this.managementDatabase = managementDatabase;
		this.eventBroker = eventBroker;
	}

	@Override
	protected void configureEndpoints(JavalinConfig config) {
		config.staticFiles.add("/web", Location.CLASSPATH);

		config.routes.post("/api/management/role/{role_name}", c -> EndpointHandler.of(new CreateRole(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/department/{department_name}", c -> EndpointHandler.of(new CreateDepartment(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/employee/clock_in/{employee_id}", c -> EndpointHandler.of(new RegisterClockIn(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.post("/api/management/employee/{account_id}",  c -> EndpointHandler.of(new AssignEmployee(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));

		config.routes.get("/api/management/employees", c -> EndpointHandler.of(new GetEmployees(managementDatabase)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/roles", c -> EndpointHandler.of(new GetRoles(managementDatabase)).handle(JavalinEndpointContext.of(c)));
		config.routes.get("/api/management/departments", c -> EndpointHandler.of(new GetDepartments(managementDatabase)).handle(JavalinEndpointContext.of(c)));

		config.routes.delete("/api/management/employee/{employee_id}", c -> EndpointHandler.of(new DeleteEmployee(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.delete("/api/management/role/{role_name}", c -> EndpointHandler.of(new DeleteRole(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
		config.routes.delete("/api/management/department/{department_name}", c -> EndpointHandler.of(new DeleteDepartment(managementDatabase, eventBroker)).handle(JavalinEndpointContext.of(c)));
	}

	@Override
	protected int defaultPort() {
		return DEFAULT_PORT;
	}
}
