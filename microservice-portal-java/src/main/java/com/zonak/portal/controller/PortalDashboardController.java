package com.zonak.portal.controller;

import com.zonak.portal.admin.AdminPortalRepository;
import com.zonak.portal.admin.Sociedad;
import com.zonak.portal.admin.DashboardInvoiceActivity;
import com.zonak.portal.service.PortalSessionService;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;


@Controller
public class PortalDashboardController {
    private final AdminPortalRepository adminPortalRepository;
    private final PortalSessionService portalSessionService;

    public PortalDashboardController(
                    AdminPortalRepository adminPortalRepository,
                    PortalSessionService portalSessionService
            ) {
                this.adminPortalRepository = adminPortalRepository;
                this.portalSessionService = portalSessionService;
            }

    @GetMapping({"/", "/portal"})
public String dashboard(HttpSession session, Model model) {

    model.addAttribute("username", session.getAttribute("username"));
    model.addAttribute("role", session.getAttribute("role"));
    model.addAttribute("tenantId", session.getAttribute("tenantId"));

    List<Sociedad> sociedades =
            portalSessionService.resolveSociedades(session);

    List<UUID> sociedadIds = sociedades.stream()
        .map(Sociedad::id)
        .toList();

System.out.println("=================================");
System.out.println("SOCIEDADES: " + sociedadIds);

List<DashboardInvoiceActivity> actividad =
        adminPortalRepository.findRecentInvoiceActivity(sociedadIds);

System.out.println("ACTIVIDADES ENCONTRADAS: " + actividad.size());
System.out.println("ACTIVIDADES: " + actividad);
System.out.println("=================================");

model.addAttribute("actividadReciente", actividad);
    return "portal/dashboard";
}

    @GetMapping("/portal/documento-soporte")
    public String documentoSoporte(Model model) {
        model.addAttribute("moduleTitle", "Emisión de Documento Soporte");
        model.addAttribute("moduleDescription", "Módulo reservado para emisión, validación y trazabilidad de documentos soporte.");
        model.addAttribute("navModule", "soporte");
        model.addAttribute("navActive", "inicio");
        return "portal/module-placeholder";
    }

    @GetMapping("/portal/nomina-electronica")
    public String nominaElectronica(Model model) {
        model.addAttribute("moduleTitle", "Nómina Electrónica");
        model.addAttribute("moduleDescription", "Módulo reservado para generación, consulta y transmisión de nómina electrónica.");
        model.addAttribute("navModule", "nomina");
        model.addAttribute("navActive", "inicio");
        return "portal/module-placeholder";
    }

    @GetMapping("/portal/configuraciones")
    public String configuraciones(Model model) {
        model.addAttribute("sociedades", adminPortalRepository.findSociedades());
        model.addAttribute("navModule", "configuracion");
        model.addAttribute("navActive", "general");
        return "portal/configuraciones";
    }

    @PostMapping("/portal/configuraciones/dian-ambiente")
    @PreAuthorize("hasRole('ADMIN')")
    public String updateDianAmbiente(
            @RequestParam UUID sociedadId,
            @RequestParam String dianAmbiente,
            RedirectAttributes redirectAttributes
    ) {
        adminPortalRepository.updateDianAmbiente(sociedadId, dianAmbiente);
        redirectAttributes.addFlashAttribute("success", "Ambiente DIAN actualizado correctamente");
        return "redirect:/portal/configuraciones";
    }
}
