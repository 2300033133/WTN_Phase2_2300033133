package com.payroll.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.FilterDefinition;
import org.springframework.cloud.gateway.handler.predicate.PredicateDefinition;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "eureka.client.enabled=false",
                "spring.cloud.discovery.enabled=false"
        })
class EmployeeServiceRouteTest {

    @Autowired
    private RouteDefinitionLocator routeDefinitionLocator;

    @Test
    void employeeRouteTargetsEmployeeServiceBeforeCatchAllBackendRoute() {
        List<RouteDefinition> routes = routeDefinitionLocator.getRouteDefinitions().collectList().block();
        RouteDefinition employeeRoute = routes.stream()
                .filter(route -> "employee-service-api".equals(route.getId())
                        || "employee-service".equals(route.getId()))
                .findFirst()
                .orElseThrow();
        RouteDefinition catchAllRoute = routes.stream()
                .filter(route -> "employee-payroll-api".equals(route.getId())
                        && route.getUri().toString().contains("employee-payroll-system"))
                .findFirst()
                .orElseThrow();

        assertEquals("lb://employee-service", employeeRoute.getUri().toString());
        assertTrue(employeeRoute.getOrder() < catchAllRoute.getOrder());
        assertTrue(employeeRoute.getPredicates().get(0).getArgs().toString().contains("/api/employees"));
        assertEquals(routes.size(), routes.stream().map(RouteDefinition::getId).distinct().count());
    }

    @Test
    void departmentRouteKeepsBackendTargetUntilCutoverAndPrecedesCatchAll() {
        List<RouteDefinition> routes = routeDefinitionLocator.getRouteDefinitions().collectList().block();
        RouteDefinition departmentRoute = routes.stream()
                .filter(route -> "department-service-api".equals(route.getId()))
                .findFirst()
                .orElseThrow();
        RouteDefinition catchAllRoute = routes.stream()
                .filter(route -> "employee-payroll-api".equals(route.getId())
                        && route.getUri().toString().contains("employee-payroll-system"))
                .findFirst()
                .orElseThrow();

        assertEquals("lb://employee-payroll-system", departmentRoute.getUri().toString());
        assertTrue(departmentRoute.getOrder() < catchAllRoute.getOrder());
        assertTrue(departmentRoute.getPredicates().get(0).getArgs().toString().contains("/api/departments"));
    }

    @Test
    void attendanceRouteTargetsLegacyBackendAndPrecedesCatchAll() {
        List<RouteDefinition> routes = routeDefinitionLocator.getRouteDefinitions().collectList().block();
        RouteDefinition attendanceRoute = routes.stream()
                .filter(route -> "attendance-service-api".equals(route.getId()))
                .findFirst()
                .orElseThrow();
        RouteDefinition catchAllRoute = routes.stream()
                .filter(route -> "employee-payroll-api".equals(route.getId()))
                .findFirst()
                .orElseThrow();

        assertEquals("lb://employee-payroll-system", attendanceRoute.getUri().toString());
        assertTrue(attendanceRoute.getOrder() < catchAllRoute.getOrder());
        assertTrue(attendanceRoute.getPredicates().get(0).getArgs().toString().contains("/api/attendance"));
    }

    @Test
    void documentationRoutesUseExpectedServicesPathsAndPrecedeCatchAll() {
        List<RouteDefinition> routes = routeDefinitionLocator.getRouteDefinitions().collectList().block();
        RouteDefinition catchAllRoute = routes.stream()
                .filter(route -> "employee-payroll-api".equals(route.getId()))
                .findFirst()
                .orElseThrow();

        List<DocumentationRouteExpectation> expectedRoutes = List.of(
                new DocumentationRouteExpectation(
                        "backend-documentation", "lb://employee-payroll-system",
                        "/backend-docs", "/api-docs"),
                new DocumentationRouteExpectation(
                        "employee-service-documentation", "lb://employee-service",
                        "/employee-service/api-docs", "/api-docs"),
                new DocumentationRouteExpectation(
                        "department-service-documentation", "lb://department-service",
                        "/department-service/api-docs", "/api-docs"),
                new DocumentationRouteExpectation(
                        "attendance-service-documentation", "lb://attendance-service",
                        "/attendance-service/v3/api-docs", "/v3/api-docs"),
                new DocumentationRouteExpectation(
                        "user-service-documentation", "lb://user-service",
                        "/user-service/v3/api-docs", "/v3/api-docs"));

        for (DocumentationRouteExpectation expected : expectedRoutes) {
            RouteDefinition route = routes.stream()
                    .filter(candidate -> expected.id().equals(candidate.getId()))
                    .findFirst()
                    .orElseThrow();
            PredicateDefinition pathPredicate = route.getPredicates().stream()
                    .filter(predicate -> "Path".equals(predicate.getName()))
                    .findFirst()
                    .orElseThrow();
            FilterDefinition rewriteFilter = route.getFilters().stream()
                    .filter(filter -> "RewritePath".equals(filter.getName()))
                    .findFirst()
                    .orElseThrow();

            assertEquals(expected.serviceUri(), route.getUri().toString(), expected.id());
            assertTrue(pathPredicate.getArgs().containsValue(expected.publicPath()), expected.id());
            assertEquals(expected.publicPath(), rewriteFilter.getArgs().get("_genkey_0"), expected.id());
            assertEquals(expected.servicePath(), rewriteFilter.getArgs().get("_genkey_1"), expected.id());
            assertTrue(route.getOrder() < catchAllRoute.getOrder(), expected.id());
        }

        RouteDefinition existingBackendDocsRoute = routes.stream()
                .filter(route -> "employee-payroll-api-docs".equals(route.getId()))
                .findFirst()
                .orElseThrow();
        assertTrue(existingBackendDocsRoute.getOrder() < catchAllRoute.getOrder());
    }

    private record DocumentationRouteExpectation(
            String id,
            String serviceUri,
            String publicPath,
            String servicePath) {
    }
}
