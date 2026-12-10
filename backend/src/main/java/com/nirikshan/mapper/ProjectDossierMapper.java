package com.nirikshan.mapper;

import com.nirikshan.dto.*;
import com.nirikshan.entity.*;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Maps domain entities into safe, presentation-ready Project Dossier and Analytics DTOs.
 * Guarantees null safety, prevents lazy loading errors, and avoids exposing internal entities.
 */
@Component
public class ProjectDossierMapper {

    public ProjectSummaryDto toSummaryDto(Project p, ProjectRiskAssessment latestAssessment) {
        if (p == null) {
            return null;
        }

        Double lat = (p.getLocationGeom() != null) ? p.getLocationGeom().getY() : null;
        Double lon = (p.getLocationGeom() != null) ? p.getLocationGeom().getX() : null;

        LatestAssessmentSummaryDto assessmentSummary = null;
        if (latestAssessment != null) {
            Double score = latestAssessment.getVerificationPriorityScore() != null
                    ? latestAssessment.getVerificationPriorityScore().doubleValue()
                    : null;
            Double dci = latestAssessment.getDataCompletenessIndex() != null
                    ? latestAssessment.getDataCompletenessIndex().doubleValue()
                    : null;
            assessmentSummary = new LatestAssessmentSummaryDto(
                    score,
                    latestAssessment.getPriorityLevel(),
                    dci,
                    latestAssessment.getCompletenessStatus(),
                    latestAssessment.getAssessmentTimestamp(),
                    latestAssessment.getModelVersion()
            );
        }

        return new ProjectSummaryDto(
                p.getId(),
                p.getWorkCode(),
                p.getTitle(),
                p.getWorkCategory(),
                p.getDistrict(),
                p.getState(),
                p.getVillageTown(),
                p.getBlockTehsil(),
                p.getEstimatedCost(),
                p.getSanctionedAmount(),
                p.getCumulativeExpenditure(),
                p.getReportedPhysicalProgressPct(),
                p.getStatus(),
                p.getRecommendedDate(),
                p.getSanctionDate(),
                p.getStipulatedCompletionDate(),
                lat,
                lon,
                assessmentSummary
        );
    }

    public ProjectMasterDto toMasterDto(Project p) {
        if (p == null) {
            return null;
        }

        Double lat = (p.getLocationGeom() != null) ? p.getLocationGeom().getY() : null;
        Double lon = (p.getLocationGeom() != null) ? p.getLocationGeom().getX() : null;
        LocationDto loc = new LocationDto(lat, lon, p.getLocationPrecision());

        String constituencyName = p.getConstituency() != null ? p.getConstituency().getName() : null;
        String constituencyHouse = p.getConstituency() != null ? p.getConstituency().getHouseType() : null;
        String mpName = p.getMp() != null ? p.getMp().getFullName() : null;
        String mpHouse = p.getMp() != null ? p.getMp().getHouse() : null;
        String districtAuthorityName = p.getDistrictAuthority() != null ? p.getDistrictAuthority().getDistrictName() : null;
        String implementingAgencyName = p.getImplementingAgency() != null ? p.getImplementingAgency().getAgencyName() : null;

        return new ProjectMasterDto(
                p.getId(),
                p.getWorkCode(),
                p.getTitle(),
                p.getDescription(),
                p.getWorkCategory(),
                p.getDistrict(),
                p.getState(),
                p.getVillageTown(),
                p.getBlockTehsil(),
                loc,
                p.getEstimatedCost(),
                p.getSanctionedAmount(),
                p.getCumulativeExpenditure(),
                p.getReportedPhysicalProgressPct(),
                p.getStatus(),
                p.getRecommendedDate(),
                p.getSanctionDate(),
                p.getWorkOrderDate(),
                p.getStipulatedCompletionDate(),
                p.getActualCompletionDate(),
                constituencyName,
                constituencyHouse,
                mpName,
                mpHouse,
                districtAuthorityName,
                implementingAgencyName,
                p.getCreatedAt(),
                p.getUpdatedAt()
        );
    }

    public SanctionOrderDto toSanctionOrderDto(SanctionOrder so) {
        if (so == null) {
            return null;
        }
        String daName = so.getDistrictAuthority() != null ? so.getDistrictAuthority().getDistrictName() : null;
        return new SanctionOrderDto(
                so.getId(),
                so.getAsNumber(),
                so.getAsDate(),
                so.getFsNumber(),
                so.getFsDate(),
                so.getSanctionedAmount(),
                so.getStipulatedMonths(),
                daName
        );
    }

    public MeasurementBookDto toMeasurementBookDto(MeasurementBook mb, List<MbEntry> entries) {
        if (mb == null) {
            return null;
        }
        List<MbEntryDto> entryDtos = (entries != null)
                ? entries.stream()
                .filter(e -> mb.getId().equals(e.getMeasurementBook() != null ? e.getMeasurementBook().getId() : null))
                .sorted(Comparator.comparing(MbEntry::getFolioPageNumber, Comparator.nullsLast(String::compareTo)))
                .map(this::toMbEntryDto)
                .collect(Collectors.toList())
                : Collections.emptyList();

        return new MeasurementBookDto(
                mb.getId(),
                mb.getMbNumber(),
                mb.getDateOfIssue(),
                mb.getCustodianJeRef(),
                mb.getSupervisingAeRef(),
                mb.getStatus(),
                entryDtos
        );
    }

    public MbEntryDto toMbEntryDto(MbEntry e) {
        if (e == null) {
            return null;
        }
        UUID mbId = e.getMeasurementBook() != null ? e.getMeasurementBook().getId() : null;
        return new MbEntryDto(
                e.getId(),
                mbId,
                e.getFolioPageNumber(),
                e.getEntryDate(),
                e.getItemCode(),
                e.getNormalizedItemDescription(),
                e.getSpecificationGrade(),
                e.getTotalQuantity(),
                e.getUnitOfMeasure(),
                e.getClaimedRate(),
                e.getTotalAmount(),
                e.getSignedByJe(),
                e.getCheckedByAe()
        );
    }

    public MilestoneBillDto toMilestoneBillDto(MilestoneBill b, List<BillItem> items, List<BillMbItemMapping> mappings) {
        if (b == null) {
            return null;
        }

        Map<UUID, List<BillMbItemMapping>> mappingsByItemId = (mappings != null)
                ? mappings.stream()
                .filter(m -> m.getBillItem() != null && m.getBillItem().getId() != null)
                .collect(Collectors.groupingBy(m -> m.getBillItem().getId()))
                : Collections.emptyMap();

        List<BillItemDto> itemDtos = (items != null)
                ? items.stream()
                .filter(item -> b.getId().equals(item.getBill() != null ? item.getBill().getId() : null))
                .sorted(Comparator.comparing(BillItem::getItemSequence, Comparator.nullsLast(Integer::compareTo)))
                .map(item -> toBillItemDto(item, mappingsByItemId.getOrDefault(item.getId(), Collections.emptyList())))
                .collect(Collectors.toList())
                : Collections.emptyList();

        return new MilestoneBillDto(
                b.getId(),
                b.getBillNumber(),
                b.getBillType(),
                b.getClaimedAmount(),
                b.getPassedAmount(),
                b.getClaimedMilestonePct(),
                b.getSubmissionDate(),
                b.getApprovalDate(),
                b.getStatus(),
                itemDtos
        );
    }

    public BillItemDto toBillItemDto(BillItem item, List<BillMbItemMapping> mappings) {
        if (item == null) {
            return null;
        }
        List<BillMbMappingDto> mappingDtos = (mappings != null)
                ? mappings.stream().map(this::toBillMbMappingDto).collect(Collectors.toList())
                : Collections.emptyList();

        return new BillItemDto(
                item.getId(),
                item.getItemSequence(),
                item.getDescription(),
                item.getClaimedQuantity(),
                item.getRate(),
                item.getClaimedAmount(),
                mappingDtos
        );
    }

    public BillMbMappingDto toBillMbMappingDto(BillMbItemMapping m) {
        if (m == null) {
            return null;
        }
        UUID mbEntryId = m.getMbEntry() != null ? m.getMbEntry().getId() : null;
        String folio = m.getMbEntry() != null ? m.getMbEntry().getFolioPageNumber() : null;
        String mbNumber = (m.getMbEntry() != null && m.getMbEntry().getMeasurementBook() != null)
                ? m.getMbEntry().getMeasurementBook().getMbNumber()
                : null;

        return new BillMbMappingDto(
                m.getId(),
                mbEntryId,
                folio,
                mbNumber,
                m.getContributingQuantity(),
                m.getContributingAmount(),
                m.getReconciliationNotes()
        );
    }

    public PaymentVoucherDto toPaymentVoucherDto(PaymentVoucher pv) {
        if (pv == null) {
            return null;
        }
        UUID billId = pv.getBill() != null ? pv.getBill().getId() : null;
        return new PaymentVoucherDto(
                pv.getId(),
                billId,
                pv.getVoucherNumber(),
                pv.getPaymentDate(),
                pv.getAmountPaid(),
                pv.getPfmsRefNumber()
        );
    }

    public WorkOrderDto toWorkOrderDto(WorkOrder wo) {
        if (wo == null) {
            return null;
        }
        ContractorSummaryDto contractor = toContractorSummaryDto(wo.getContractor());
        return new WorkOrderDto(
                wo.getId(),
                wo.getWorkOrderNumber(),
                wo.getIssueDate(),
                wo.getAwardedAmount(),
                wo.getStipulatedStartDate(),
                wo.getStipulatedCompletionDate(),
                wo.getDocumentReferenceUri(),
                contractor
        );
    }

    public ContractorSummaryDto toContractorSummaryDto(ContractorRecord cr) {
        if (cr == null) {
            return null;
        }
        String agencyName = cr.getReportingAgency() != null ? cr.getReportingAgency().getAgencyName() : null;
        return new ContractorSummaryDto(
                cr.getId(),
                cr.getReportedName(),
                cr.getRegistrationGrade(),
                agencyName
        );
    }

    public FieldInspectionDto toFieldInspectionDto(FieldInspectionReport ir) {
        if (ir == null) {
            return null;
        }
        List<String> checkpoints = new ArrayList<>();
        if (ir.getInspectionRemarks() != null && !ir.getInspectionRemarks().isBlank()) {
            checkpoints.add(ir.getInspectionRemarks());
        }
        if (ir.getMeasurementVerificationStatus() != null) {
            checkpoints.add("Measurement status: " + ir.getMeasurementVerificationStatus());
        }

        return new FieldInspectionDto(
                ir.getId(),
                ir.getInspectionDate(),
                ir.getInspectingOfficerRef(),
                ir.getObservedPhysicalStage(),
                null,
                ir.getInspectionRemarks(),
                ir.getInspectingOfficerRef(),
                checkpoints
        );
    }

    public PhotoEvidenceDto toPhotoEvidenceDto(ProjectPhoto photo) {
        if (photo == null) {
            return null;
        }
        UUID evidenceRecordId = photo.getEvidenceRecord() != null ? photo.getEvidenceRecord().getId() : null;
        String photoUrl = (photo.getEvidenceRecord() != null)
                ? photo.getEvidenceRecord().getDocumentReferenceUri()
                : null;

        return new PhotoEvidenceDto(
                photo.getId(),
                evidenceRecordId,
                photoUrl,
                photo.getClaimedConstructionStage(),
                photo.getClaimedConstructionStage(),
                photo.getExifCaptureTimestamp(),
                photo.getExifLatitude(),
                photo.getExifLongitude(),
                photo.getPerceptualHash(),
                photo.getCvPredictedStage(),
                photo.getIsTimestampContradictory() || photo.getIsStageMismatch()
        );
    }

    public EvidenceRecordDto toEvidenceRecordDto(EvidenceRecord er) {
        if (er == null) {
            return null;
        }
        return new EvidenceRecordDto(
                er.getId(),
                er.getEvidenceType(),
                er.getSourceReferenceId(),
                er.getSha256Hash(),
                er.getSourceType(),
                er.getVerificationStatus(),
                er.getIngestionTimestamp()
        );
    }
}
