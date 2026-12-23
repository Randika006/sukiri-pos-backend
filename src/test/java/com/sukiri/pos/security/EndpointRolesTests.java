package com.sukiri.pos.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EndpointRolesTests {

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping mappings;

	/** If this fails for a new endpoint, limit it to admins or add it here on purpose. */
	@Test
	void onlyTheseEndpointsAreOpenToCashiers() {
		Set<String> open = new TreeSet<>();
		mappings.getHandlerMethods().forEach((mapping, method) -> {
			if (method.getBeanType().getPackageName().startsWith("com.sukiri.pos") && !isForAdmins(method)) {
				mapping.getMethodsCondition()
					.getMethods()
					.forEach(verb -> mapping.getPatternValues().forEach(path -> open.add(verb + " " + path)));
			}
		});

		assertThat(open).containsExactlyInAnyOrder("POST /api/auth/login", "POST /api/auth/refresh",
				"POST /api/auth/logout", "GET /api/auth/me", "POST /api/auth/change-password", "GET /api/categories",
				"GET /api/categories/{id}", "GET /api/items", "GET /api/items/{id}", "GET /api/reports/low-stock",
				"GET /api/settings", "GET /api/customers", "POST /api/customers", "GET /api/customers/{id}",
				"PUT /api/customers/{id}", "GET /api/customers/{id}/orders", "GET /api/orders", "POST /api/orders",
				"GET /api/orders/{id}", "GET /api/orders/by-key/{requestKey}", "PATCH /api/orders/{id}", "POST /api/orders/{id}/lines",
				"PUT /api/orders/{id}/lines/{lineId}", "DELETE /api/orders/{id}/lines/{lineId}",
				"PUT /api/orders/{id}/discount", "PUT /api/orders/{id}/lines/{lineId}/discount",
				"POST /api/orders/{id}/cancel", "POST /api/orders/{id}/kots", "GET /api/orders/{id}/kots",
				"POST /api/orders/{id}/lines/{lineId}/cancel", "POST /api/kots/{id}/reprint",
				"GET /api/print-jobs/{id}", "POST /api/shifts", "GET /api/shifts/current", "GET /api/shifts/{id}",
				"POST /api/shifts/{id}/movements", "POST /api/shifts/{id}/close",
				"POST /api/shifts/{id}/report/print", "GET /api/orders/{id}/bill",
				"GET /api/orders/{id}/bill/preview",
				"POST /api/orders/{id}/bill/print", "POST /api/orders/{id}/payment", "POST /api/orders/{id}/void",
				"GET /api/orders/{id}/tax-invoice", "POST /api/orders/{id}/tax-invoice",
				"POST /api/orders/{id}/tax-invoice/print",
				"GET /api/item-images/{imageId}");
	}

	private static boolean isForAdmins(HandlerMethod method) {
		PreAuthorize rule = AnnotatedElementUtils.findMergedAnnotation(method.getMethod(), PreAuthorize.class);
		if (rule == null) {
			rule = AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), PreAuthorize.class);
		}
		return rule != null && rule.value().equals("hasRole('ADMIN')");
	}

}
