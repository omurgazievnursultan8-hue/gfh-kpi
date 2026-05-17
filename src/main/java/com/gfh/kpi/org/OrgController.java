package com.gfh.kpi.org;

import com.gfh.kpi.org.dto.CreateOrgUnitRequest;
import com.gfh.kpi.org.dto.OrgTreeNode;
import com.gfh.kpi.org.dto.OrgUnitResponse;
import com.gfh.kpi.org.dto.UpdateOrgUnitRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/org")
public class OrgController {

    private final OrgService orgService;

    public OrgController(OrgService orgService) {
        this.orgService = orgService;
    }

    @GetMapping("/structure")
    @PreAuthorize("hasAnyRole('ADMIN','CHAIRMAN')")
    public List<OrgTreeNode> structure() {
        return orgService.getStructure();
    }

    @PostMapping("/units")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public OrgUnitResponse create(@Valid @RequestBody CreateOrgUnitRequest request) {
        return orgService.create(request);
    }

    @PutMapping("/units/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public OrgUnitResponse update(@PathVariable Long id,
                                  @Valid @RequestBody UpdateOrgUnitRequest request) {
        return orgService.update(id, request);
    }

    @DeleteMapping("/units/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> delete(@PathVariable Long id) {
        orgService.delete(id);
        return Map.of("success", true);
    }
}
