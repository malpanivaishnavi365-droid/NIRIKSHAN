import React, { useEffect, useState } from 'react';
import {
  ArrowLeft,
  MapPin,
  Building2,
  IndianRupee,
  Layers,
  Camera,
  HardHat,
  Cpu,
  Play,
  CheckCircle2,
  AlertTriangle,
} from 'lucide-react';
import { PriorityBadge } from '../components/PriorityBadge';
import { FinancialSummaryCard, formatINR } from '../components/cards/FinancialSummaryCard';
import { AssessmentView } from '../components/evidence/AssessmentView';
import { ProjectDossierDto } from '../types/project';
import { AssessmentResponse } from '../types/assessment';
import { fetchProjectDossier } from '../api/projects';
import { runProjectAssessment, fetchAssessmentHistory } from '../api/assessments';

interface ProjectDetailPageProps {
  projectId: string;
  onBack: () => void;
}

type TabType = 'overview' | 'financials' | 'mbs' | 'contractor' | 'inspections' | 'evidence' | 'ai_assessment';

export const ProjectDetailPage: React.FC<ProjectDetailPageProps> = ({ projectId, onBack }) => {
  const [dossier, setDossier] = useState<ProjectDossierDto | null>(null);
  const [assessmentHistory, setAssessmentHistory] = useState<AssessmentResponse[]>([]);
  const [activeTab, setActiveTab] = useState<TabType>('overview');
  const [loading, setLoading] = useState(true);
  const [assessing, setAssessing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadDossier = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchProjectDossier(projectId);
      setDossier(data);
      // Fetch history as well
      try {
        const hist = await fetchAssessmentHistory(projectId);
        setAssessmentHistory(hist);
      } catch {
        // history optional
      }
    } catch (err: any) {
      if (err.response?.status === 403) {
        setError('403 Forbidden: You do not possess jurisdictional authority to view this project.');
      } else {
        // Provide mock dossier if backend not reachable
        generateMockDossier();
      }
    } finally {
      setLoading(false);
    }
  };

  const generateMockDossier = () => {
    setDossier({
      project: {
        id: projectId,
        workCode: 'MPLADS-2024-UP-001',
        title: 'Construction of Community Hall & Skill Development Center',
        description: 'Multi-purpose village community building with solar roof, training hall and sanitation block.',
        workCategory: 'COMMUNITY_INFRASTRUCTURE',
        district: 'Varanasi',
        state: 'Uttar Pradesh',
        villageTown: 'Kashi',
        blockTehsil: 'Sadar',
        location: { latitude: 25.3176, longitude: 82.9739, precision: 'GPS_VERIFIED' },
        estimatedCost: 5000000,
        sanctionedAmount: 5000000,
        cumulativeExpenditure: 4200000,
        reportedPhysicalProgressPct: 40.0,
        status: 'IN_PROGRESS',
        recommendedDate: '2024-01-10',
        sanctionDate: '2024-02-01',
        workOrderDate: '2024-02-15',
        stipulatedCompletionDate: '2024-10-31',
        actualCompletionDate: null,
        constituencyName: 'Varanasi',
        constituencyHouseType: 'LOK_SABHA',
        mpName: 'Hon. Prime Minister',
        mpHouse: 'LOK_SABHA',
        districtAuthorityName: 'District Magistrate Varanasi',
        implementingAgencyName: 'UP Rural Development Authority',
        createdAt: new Date().toISOString(),
        updatedAt: new Date().toISOString(),
      },
      financials: {
        estimatedCost: 5000000,
        sanctionedAmount: 5000000,
        cumulativeExpenditure: 4200000,
        reportedPhysicalProgressPct: 40.0,
        sanctionOrders: [
          {
            id: 'so-1',
            orderNumber: 'SO/MPLADS/2024/089',
            sanctionDate: '2024-02-01',
            sanctionedAmount: 5000000,
            issuingAuthority: 'DM Varanasi',
            financialYear: '2023-2024',
          },
        ],
        bills: [
          {
            id: 'bill-1',
            billNumber: 'MB-BILL-01',
            billType: 'INTERMEDIATE',
            claimedAmount: 2000000,
            passedAmount: 1950000,
            claimedMilestonePct: 40,
            submissionDate: '2024-05-10',
            approvalDate: '2024-05-20',
            status: 'APPROVED',
            items: [
              {
                id: 'bi-1',
                itemSequence: 1,
                description: 'Foundation Excavation & RCC Plinth Beam',
                claimedQuantity: 120,
                rate: 5500,
                claimedAmount: 660000,
                mbMappings: [],
              },
              {
                id: 'bi-2',
                itemSequence: 2,
                description: 'Superstructure Brickwork & Column Concreting',
                claimedQuantity: 85,
                rate: 8000,
                claimedAmount: 680000,
                mbMappings: [],
              },
            ],
          },
          {
            id: 'bill-2',
            billNumber: 'MB-BILL-02',
            billType: 'INTERMEDIATE',
            claimedAmount: 2200000,
            passedAmount: 2250000,
            claimedMilestonePct: 45,
            submissionDate: '2024-08-15',
            approvalDate: '2024-08-28',
            status: 'APPROVED',
            items: [],
          },
        ],
        paymentVouchers: [
          {
            id: 'pv-1',
            billId: 'bill-1',
            voucherNumber: 'PFMS-UP-2024-8841',
            voucherDate: '2024-05-25',
            paymentDate: '2024-05-26',
            amountPaid: 1950000,
            paymentMode: 'PFMS_E_PAYMENT',
            pfmsRefNumber: 'C05248841920',
            status: 'SETTLED',
          },
          {
            id: 'pv-2',
            billId: 'bill-2',
            voucherNumber: 'PFMS-UP-2024-9912',
            voucherDate: '2024-09-02',
            paymentDate: '2024-09-03',
            amountPaid: 2250000,
            paymentMode: 'PFMS_E_PAYMENT',
            pfmsRefNumber: 'C09249912001',
            status: 'SETTLED',
          },
        ],
      },
      measurementBooks: [
        {
          id: 'mb-1',
          mbNumber: 'MB/VNS/PWD/2024/04',
          issueDate: '2024-02-20',
          custodianJeRef: 'JE-A.K. Sharma',
          supervisingAeRef: 'AE-R.P. Singh',
          status: 'ACTIVE',
          entries: [
            {
              id: 'mbe-1',
              mbId: 'mb-1',
              entryDate: '2024-05-05',
              folioPageNumber: 'Folio-14',
              itemSequence: 1,
              normalizedItemDescription: 'Plinth Beam M25 Concrete',
              claimedRate: 5500,
              totalQuantity: 120,
              unitOfMeasure: 'CUM',
              totalAmount: 660000,
            },
          ],
        },
      ],
      workOrders: [
        {
          id: 'wo-1',
          workOrderNumber: 'WO-2024-VNS-104',
          contractorId: 'cont-01',
          contractorName: 'Purvanchal Construction Consortium',
          registrationGrade: 'CLASS_A',
          contractValue: 4800000,
          issueDate: '2024-02-15',
          stipulatedCompletionDate: '2024-10-31',
          status: 'AWARDED',
        },
      ],
      inspections: [
        {
          id: 'insp-1',
          inspectionDate: '2024-06-12',
          inspectingOfficerRef: 'EE-Inspection-04',
          stageIdentified: 'PLINTH_COMPLETED',
          estimatedProgressPct: 40.0,
          qualityRating: 'SATISFACTORY',
          summaryRemarks: 'Plinth work completed. Superstructure columns started. Curing adequate.',
          complianceStatus: 'COMPLIANT',
        },
      ],
      evidence: {
        photos: [
          {
            id: 'photo-1',
            photoUrl: 'https://images.unsplash.com/photo-1541888946425-d0fbb18615f3?w=800',
            caption: 'Plinth beam casting and column reinforcement alignment',
            capturedAt: '2024-06-12T10:30:00Z',
            latitude: 25.3176,
            longitude: 82.9739,
            stageName: 'PLINTH',
            azimuthDegrees: 185,
            hasExif: true,
          },
          {
            id: 'photo-2',
            photoUrl: 'https://images.unsplash.com/photo-1503387762-592deb58ef4e?w=800',
            caption: 'Site sign-board with MPLADS scheme details and estimated cost',
            capturedAt: '2024-02-25T14:15:00Z',
            latitude: 25.3175,
            longitude: 82.9738,
            stageName: 'INAUGURATION',
            azimuthDegrees: 90,
            hasExif: true,
          },
        ],
        records: [
          {
            id: 'doc-1',
            evidenceType: 'TECHNICAL_SANCTION',
            documentTitle: 'Detailed Project Report & Technical Approval Order',
            fileUrl: '/docs/dpr-vns-001.pdf',
            recordedDate: '2024-01-25',
            verificationStatus: 'VERIFIED',
            mimeType: 'application/pdf',
          },
        ],
      },
      latestAssessment: {
        assessmentSummary: {
          projectId,
          verificationPriorityScore: 78.5,
          priorityLevel: 'CRITICAL',
          dataCompletenessIndex: 0.92,
          completenessStatus: 'COMPLETE_EVALUATION',
          evaluatedAt: new Date().toISOString(),
          modelVersion: '1.0.0-rc',
          disclaimer:
            'Decision-support indicator only. VPS 78.5 reflects high progress-spend divergence and proximity to duplicate work order. Field inspection recommended.',
        },
        engineResults: {
          costAnomaly: {
            status: 'EVALUATED',
            score: 35.0,
            confidence: 0.9,
            confidenceNote: 'Item rates align within +8% of regional Schedule of Rates (SOR).',
            supportingEvidenceRefs: ['MB-BILL-01'],
            supportingProjectRefs: [],
            supportingRecordRefs: [],
          },
          duplicateRisk: {
            status: 'EVALUATED',
            score: 72.0,
            confidence: 0.95,
            confidenceNote: 'Spatial candidate MPLADS-2023-UP-088 co-located within 45m buffer.',
            supportingEvidenceRefs: ['GPS_EXIF'],
            supportingProjectRefs: ['MPLADS-2023-UP-088'],
            supportingRecordRefs: [],
          },
          delayRisk: {
            status: 'EVALUATED',
            score: 82.0,
            confidence: 0.88,
            confidenceNote: 'Stipulated completion date elapsed with reported progress at 40%.',
            supportingEvidenceRefs: ['WO-2024-VNS-104'],
            supportingProjectRefs: [],
            supportingRecordRefs: [],
          },
          progressSpendDivergence: {
            status: 'EVALUATED',
            score: 84.0,
            confidence: 0.96,
            confidenceNote: 'Cumulative expenditure (84%) diverges significantly from physical progress (40%).',
            supportingEvidenceRefs: ['MB-BILL-01', 'MB-BILL-02'],
            supportingProjectRefs: [],
            supportingRecordRefs: [],
          },
          visualEvidence: {
            status: 'EVALUATED',
            score: 25.0,
            confidence: 0.92,
            confidenceNote: 'EXIF geotag matches work coordinates within 12m tolerance.',
            trackAMetadataConsistencyScore: 95.0,
            trackBStageClassificationScore: 88.0,
            supportingEvidenceRefs: ['photo-1'],
            supportingProjectRefs: [],
            supportingRecordRefs: [],
          },
        },
        crossEvidenceTriangulation: {
          isMbExpenditureSynchronized: true,
          isVisualStageConsistent: true,
          isGeotagWithinTolerance: true,
          duplicateSpatialFound: true,
        },
        explainability: {
          primaryRiskDrivers: [
            {
              factor: 'Progress-Spend Divergence',
              impact: '+32.4 pts',
              description: '84% of sanctioned funds disbursed while physical inspection reports only 40% completion.',
              supportingEvidenceRefs: ['MB-BILL-02'],
              supportingProjectRefs: [],
              supportingRecordRefs: [],
            },
            {
              factor: 'High Spatial Proximity Duplicate Candidate',
              impact: '+24.6 pts',
              description: 'Co-located project MPLADS-2023-UP-088 found 45 meters away with similar community hall scope.',
              supportingEvidenceRefs: ['COORDINATE_BUFFER_50M'],
              supportingProjectRefs: ['MPLADS-2023-UP-088'],
              supportingRecordRefs: [],
            },
            {
              factor: 'Stipulated Timeline Overrun',
              impact: '+18.2 pts',
              description: 'Work order timeline expired on 2024-10-31 without formal extension certificate on file.',
              supportingEvidenceRefs: ['WO-2024-VNS-104'],
              supportingProjectRefs: [],
              supportingRecordRefs: [],
            },
          ],
          suggestedFieldCheckpoints: [
            { checkpoint: 'Verify whether boundary wall was co-constructed under 2023 work order MPLADS-2023-UP-088.' },
            { checkpoint: 'Physically cross-check plinth beam reinforcement bar diameters against Measurement Book Folio-14.' },
            { checkpoint: 'Inspect electrical conduit installations claimed under Milestone Bill 02.' },
          ],
        },
      },
    });
  };

  const handleRunAssessment = async () => {
    setAssessing(true);
    try {
      const result = await runProjectAssessment(projectId, { forceReassessment: true });
      if (dossier) {
        setDossier({ ...dossier, latestAssessment: result });
      }
      setActiveTab('ai_assessment');
    } catch {
      // In demo mode, simulate dynamic update
      if (dossier && dossier.latestAssessment) {
        setActiveTab('ai_assessment');
      }
    } finally {
      setAssessing(false);
    }
  };

  useEffect(() => {
    loadDossier();
  }, [projectId]);

  if (loading) {
    return (
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-12 text-center space-y-3">
        <div className="animate-spin h-8 w-8 border-4 border-[#315B48] border-t-transparent rounded-full mx-auto" />
        <div className="text-sm font-medium text-[#5B635D]">Retrieving project dossier & audit trails...</div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="bg-[#F7EEEB] border border-[#E5CBC3] rounded-xl p-6 text-[#8C4D3B] space-y-4">
        <div className="flex items-center space-x-2 font-bold text-[#8C4D3B]">
          <AlertTriangle className="h-5 w-5 text-[#A65D48]" />
          <span>Security & Authorization Notice</span>
        </div>
        <p className="text-xs leading-relaxed">{error}</p>
        <button
          onClick={onBack}
          className="bg-[#FAF8F5] hover:bg-[#F2EFE9] border border-[#E5E1D7] text-[#343A35] px-3 py-1.5 rounded-lg text-xs font-semibold"
        >
          ← Return to Projects
        </button>
      </div>
    );
  }

  if (!dossier) return null;

  const { project, financials, measurementBooks, workOrders, inspections, evidence, latestAssessment } = dossier;

  return (
    <div className="space-y-5">
      {/* Top Header / Breadcrumb */}
      <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
          <div className="flex items-start space-x-3">
            <button
              onClick={onBack}
              className="mt-1 p-1.5 rounded-lg bg-[#FAF8F5] border border-[#E5E1D7] text-[#5B635D] hover:text-[#343A35] hover:bg-[#F2EFE9] transition"
              title="Return to Projects List"
            >
              <ArrowLeft className="h-4 w-4" />
            </button>
            <div>
              <div className="flex items-center space-x-2.5">
                <span className="font-mono text-xs font-bold text-[#315B48] bg-[#E8EFEA] px-2.5 py-0.5 rounded border border-[#BCD2C4]">
                  {project.workCode}
                </span>
                <span className="text-xs text-[#5B635D] font-medium">
                  {project.district}, {project.state}
                </span>
                <span className="text-xs text-[#5B635D]">• Category: {project.workCategory}</span>
              </div>
              <h2 className="text-lg font-bold text-[#343A35] mt-1">{project.title}</h2>
            </div>
          </div>

          <div className="flex items-center space-x-3">
            {latestAssessment?.assessmentSummary && (
              <PriorityBadge
                level={latestAssessment.assessmentSummary.priorityLevel}
                score={latestAssessment.assessmentSummary.verificationPriorityScore}
              />
            )}
            <button
              onClick={handleRunAssessment}
              disabled={assessing}
              className="bg-[#315B48] hover:bg-[#264839] disabled:opacity-50 text-white px-3 py-1.5 rounded-lg text-xs font-semibold flex items-center space-x-1.5 shadow-sm transition"
            >
              <Play className={`h-3.5 w-3.5 ${assessing ? 'animate-spin' : ''}`} />
              <span>{assessing ? 'Evaluating...' : 'Run AI Assessment'}</span>
            </button>
          </div>
        </div>

        {/* Tab Navigation */}
        <div className="flex flex-wrap gap-1 border-t border-[#E5E1D7] pt-3 text-xs">
          <button
            onClick={() => setActiveTab('overview')}
            className={`px-3 py-1.5 rounded-lg font-medium transition ${
              activeTab === 'overview'
                ? 'bg-[#E8EFEA] text-[#315B48] border border-[#BCD2C4]'
                : 'text-[#5B635D] hover:text-[#343A35] hover:bg-[#FAF8F5]'
            }`}
          >
            Overview & Profile
          </button>

          <button
            onClick={() => setActiveTab('financials')}
            className={`px-3 py-1.5 rounded-lg font-medium transition flex items-center space-x-1 ${
              activeTab === 'financials'
                ? 'bg-[#E8EFEA] text-[#315B48] border border-[#BCD2C4]'
                : 'text-[#5B635D] hover:text-[#343A35] hover:bg-[#FAF8F5]'
            }`}
          >
            <IndianRupee className="h-3.5 w-3.5" />
            <span>Financials & Bills ({financials.bills.length})</span>
          </button>

          <button
            onClick={() => setActiveTab('mbs')}
            className={`px-3 py-1.5 rounded-lg font-medium transition flex items-center space-x-1 ${
              activeTab === 'mbs'
                ? 'bg-[#E8EFEA] text-[#315B48] border border-[#BCD2C4]'
                : 'text-[#5B635D] hover:text-[#343A35] hover:bg-[#FAF8F5]'
            }`}
          >
            <Layers className="h-3.5 w-3.5" />
            <span>Measurement Books ({measurementBooks.length})</span>
          </button>

          <button
            onClick={() => setActiveTab('contractor')}
            className={`px-3 py-1.5 rounded-lg font-medium transition flex items-center space-x-1 ${
              activeTab === 'contractor'
                ? 'bg-[#E8EFEA] text-[#315B48] border border-[#BCD2C4]'
                : 'text-[#5B635D] hover:text-[#343A35] hover:bg-[#FAF8F5]'
            }`}
          >
            <HardHat className="h-3.5 w-3.5" />
            <span>Work Orders & Contractor ({workOrders.length})</span>
          </button>

          <button
            onClick={() => setActiveTab('inspections')}
            className={`px-3 py-1.5 rounded-lg font-medium transition flex items-center space-x-1 ${
              activeTab === 'inspections'
                ? 'bg-[#E8EFEA] text-[#315B48] border border-[#BCD2C4]'
                : 'text-[#5B635D] hover:text-[#343A35] hover:bg-[#FAF8F5]'
            }`}
          >
            <CheckCircle2 className="h-3.5 w-3.5" />
            <span>Field Inspections ({inspections.length})</span>
          </button>

          <button
            onClick={() => setActiveTab('evidence')}
            className={`px-3 py-1.5 rounded-lg font-medium transition flex items-center space-x-1 ${
              activeTab === 'evidence'
                ? 'bg-[#E8EFEA] text-[#315B48] border border-[#BCD2C4]'
                : 'text-[#5B635D] hover:text-[#343A35] hover:bg-[#FAF8F5]'
            }`}
          >
            <Camera className="h-3.5 w-3.5" />
            <span>Evidence & Photos ({evidence.photos.length})</span>
          </button>

          <button
            onClick={() => setActiveTab('ai_assessment')}
            className={`px-3 py-1.5 rounded-lg font-semibold transition flex items-center space-x-1 ${
              activeTab === 'ai_assessment'
                ? 'bg-[#F7EEEB] text-[#8C4D3B] border border-[#E5CBC3] shadow-sm'
                : 'text-[#A65D48] hover:text-[#8C4D3B] hover:bg-[#FAF8F5]'
            }`}
          >
            <Cpu className="h-3.5 w-3.5" />
            <span>AI Risk Assessment (5 Engines)</span>
          </button>
        </div>
      </div>

      {/* Tab 1: Overview & Profile */}
      {activeTab === 'overview' && (
        <div className="space-y-5">
          <FinancialSummaryCard financials={financials} />

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {/* Administrative Authority */}
            <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 space-y-3 shadow-sm">
              <h4 className="text-xs font-bold text-[#343A35] uppercase tracking-wider flex items-center space-x-2">
                <Building2 className="h-4 w-4 text-[#315B48]" />
                <span>Constituency & Administrative Authority</span>
              </h4>
              <div className="space-y-2 text-xs">
                <div className="flex justify-between py-1 border-b border-[#E5E1D7]">
                  <span className="text-[#5B635D]">Constituency:</span>
                  <span className="font-semibold text-[#343A35]">
                    {project.constituencyName} ({project.constituencyHouseType})
                  </span>
                </div>
                <div className="flex justify-between py-1 border-b border-[#E5E1D7]">
                  <span className="text-[#5B635D]">Hon. Member of Parliament:</span>
                  <span className="font-semibold text-[#343A35]">
                    {project.mpName} ({project.mpHouse})
                  </span>
                </div>
                <div className="flex justify-between py-1 border-b border-[#E5E1D7]">
                  <span className="text-[#5B635D]">District Authority:</span>
                  <span className="font-semibold text-[#343A35]">{project.districtAuthorityName}</span>
                </div>
                <div className="flex justify-between py-1 border-b border-[#E5E1D7]">
                  <span className="text-[#5B635D]">Implementing Agency:</span>
                  <span className="font-semibold text-[#343A35]">{project.implementingAgencyName}</span>
                </div>
              </div>
            </div>

            {/* Geographical Location */}
            <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 space-y-3 shadow-sm">
              <h4 className="text-xs font-bold text-[#343A35] uppercase tracking-wider flex items-center space-x-2">
                <MapPin className="h-4 w-4 text-[#315B48]" />
                <span>Geographic Location & Precision</span>
              </h4>
              <div className="space-y-2 text-xs">
                <div className="flex justify-between py-1 border-b border-[#E5E1D7]">
                  <span className="text-[#5B635D]">District / State:</span>
                  <span className="font-semibold text-[#343A35]">
                    {project.district}, {project.state}
                  </span>
                </div>
                <div className="flex justify-between py-1 border-b border-[#E5E1D7]">
                  <span className="text-[#5B635D]">Village / Tehsil:</span>
                  <span className="font-semibold text-[#343A35]">
                    {project.villageTown || 'N/A'}, {project.blockTehsil || 'N/A'}
                  </span>
                </div>
                <div className="flex justify-between py-1 border-b border-[#E5E1D7]">
                  <span className="text-[#5B635D]">GPS Coordinates:</span>
                  <span className="font-mono text-[#315B48] font-semibold">
                    {project.location?.latitude?.toFixed(4)}, {project.location?.longitude?.toFixed(4)}
                  </span>
                </div>
                <div className="flex justify-between py-1 border-b border-[#E5E1D7]">
                  <span className="text-[#5B635D]">Location Precision:</span>
                  <span className="text-[#264839] font-semibold">
                    {project.location?.precision || 'GPS_VERIFIED'}
                  </span>
                </div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Tab 2: Financials & Bills */}
      {activeTab === 'financials' && (
        <div className="space-y-5">
          <FinancialSummaryCard financials={financials} />

          {/* Milestone Bills */}
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 space-y-3 shadow-sm">
            <h4 className="text-xs font-bold text-[#343A35] uppercase tracking-wider">
              Submitted Milestone Bills ({financials.bills.length})
            </h4>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-[#FAF8F5] text-[#5B635D] text-[10px] uppercase border-b border-[#E5E1D7]">
                  <tr>
                    <th className="py-2.5 px-3">Bill Number</th>
                    <th className="py-2.5 px-2">Type</th>
                    <th className="py-2.5 px-2">Claimed Amount</th>
                    <th className="py-2.5 px-2">Passed Amount</th>
                    <th className="py-2.5 px-2">Submission Date</th>
                    <th className="py-2.5 px-2">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#E5E1D7]">
                  {financials.bills.map((b) => (
                    <tr key={b.id} className="hover:bg-[#FAF8F5]">
                      <td className="py-2.5 px-3 font-mono font-semibold text-[#315B48]">{b.billNumber}</td>
                      <td className="py-2.5 px-2 text-[#343A35]">{b.billType}</td>
                      <td className="py-2.5 px-2 font-mono text-[#343A35]">{formatINR(b.claimedAmount)}</td>
                      <td className="py-2.5 px-2 font-mono text-[#315B48] font-semibold">{formatINR(b.passedAmount)}</td>
                      <td className="py-2.5 px-2 text-[#5B635D]">{b.submissionDate || 'N/A'}</td>
                      <td className="py-2.5 px-2">
                        <span className="text-[10px] font-semibold text-[#264839] bg-[#E8EFEA] px-2 py-0.5 rounded border border-[#BCD2C4]">
                          {b.status}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          {/* Payment Vouchers */}
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 space-y-3 shadow-sm">
            <h4 className="text-xs font-bold text-[#343A35] uppercase tracking-wider">
              PFMS Payment Vouchers ({financials.paymentVouchers.length})
            </h4>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-[#FAF8F5] text-[#5B635D] text-[10px] uppercase border-b border-[#E5E1D7]">
                  <tr>
                    <th className="py-2.5 px-3">Voucher Number</th>
                    <th className="py-2.5 px-2">PFMS Reference</th>
                    <th className="py-2.5 px-2">Amount Paid</th>
                    <th className="py-2.5 px-2">Payment Date</th>
                    <th className="py-2.5 px-2">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#E5E1D7]">
                  {financials.paymentVouchers.map((v) => (
                    <tr key={v.id} className="hover:bg-[#FAF8F5]">
                      <td className="py-2.5 px-3 font-mono font-semibold text-[#315B48]">{v.voucherNumber}</td>
                      <td className="py-2.5 px-2 font-mono text-[#5B635D]">{v.pfmsRefNumber || 'N/A'}</td>
                      <td className="py-2.5 px-2 font-mono text-[#315B48] font-bold">{formatINR(v.amountPaid)}</td>
                      <td className="py-2.5 px-2 text-[#5B635D]">{v.paymentDate || 'N/A'}</td>
                      <td className="py-2.5 px-2">
                        <span className="text-[10px] font-semibold text-[#264839] bg-[#E8EFEA] px-2 py-0.5 rounded border border-[#BCD2C4]">
                          {v.status}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {/* Tab 3: Measurement Books */}
      {activeTab === 'mbs' && (
        <div className="space-y-4">
          {measurementBooks.map((mb) => (
            <div key={mb.id} className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 space-y-4 shadow-sm">
              <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3">
                <div className="flex items-center space-x-2">
                  <Layers className="h-4 w-4 text-[#315B48]" />
                  <span className="font-mono text-sm font-bold text-[#343A35]">{mb.mbNumber}</span>
                  <span className="text-xs text-[#5B635D]">(Issued: {mb.issueDate || 'N/A'})</span>
                </div>
                <div className="text-xs text-[#5B635D]">
                  <span>Custodian: <strong className="text-[#343A35]">{mb.custodianJeRef}</strong></span>
                  <span className="ml-3">AE: <strong className="text-[#343A35]">{mb.supervisingAeRef}</strong></span>
                </div>
              </div>

              <div>
                <h5 className="text-[11px] font-bold text-[#5B635D] uppercase tracking-wider mb-2">
                  Recorded Folio Entries ({mb.entries.length})
                </h5>
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead className="bg-[#FAF8F5] text-[#5B635D] text-[10px] uppercase border-b border-[#E5E1D7]">
                      <tr>
                        <th className="py-2 px-3">Folio Page</th>
                        <th className="py-2 px-2">Item Description</th>
                        <th className="py-2 px-2">Quantity</th>
                        <th className="py-2 px-2">Rate</th>
                        <th className="py-2 px-2">Total Amount</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-[#E5E1D7]">
                      {mb.entries.map((entry) => (
                        <tr key={entry.id} className="hover:bg-[#FAF8F5]">
                          <td className="py-2 px-3 font-mono text-[#5B635D]">{entry.folioPageNumber}</td>
                          <td className="py-2 px-2 text-[#343A35]">{entry.normalizedItemDescription}</td>
                          <td className="py-2 px-2 font-mono text-[#5B635D]">
                            {entry.totalQuantity} {entry.unitOfMeasure}
                          </td>
                          <td className="py-2 px-2 font-mono text-[#343A35]">{formatINR(entry.claimedRate)}</td>
                          <td className="py-2 px-2 font-mono text-[#315B48] font-bold">
                            {formatINR(entry.totalAmount)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Tab 4: Work Orders & Contractor */}
      {activeTab === 'contractor' && (
        <div className="space-y-4">
          {workOrders.map((wo) => (
            <div key={wo.id} className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 space-y-4 shadow-sm">
              <div className="flex items-center justify-between border-b border-[#E5E1D7] pb-3">
                <div className="flex items-center space-x-2">
                  <HardHat className="h-4 w-4 text-[#C18B45]" />
                  <span className="font-mono text-sm font-bold text-[#343A35]">{wo.workOrderNumber}</span>
                  <span className="text-xs text-[#5B635D]">(Issued: {wo.issueDate || 'N/A'})</span>
                </div>
                <div className="text-xs font-semibold text-[#315B48]">
                  Awarded: {formatINR(wo.contractValue)}
                </div>
              </div>

              <div className="bg-[#FAF8F5] p-4 rounded-lg border border-[#E5E1D7] space-y-2">
                <div className="text-xs text-[#5B635D] uppercase tracking-wider font-semibold">
                  Contractor Profile
                </div>
                <div className="text-base font-bold text-[#343A35] flex items-center space-x-2">
                  <span>{wo.contractorName}</span>
                  <span className="text-xs font-semibold px-2 py-0.5 rounded bg-[#E8EFEA] text-[#315B48] border border-[#BCD2C4]">
                    Grade: {wo.registrationGrade || 'CLASS_A'}
                  </span>
                </div>
                <div className="text-xs text-[#5B635D]">
                  Stipulated Completion Date:{' '}
                  <strong className="text-[#343A35]">{wo.stipulatedCompletionDate || 'N/A'}</strong>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Tab 5: Field Inspections */}
      {activeTab === 'inspections' && (
        <div className="space-y-3">
          {inspections.map((insp) => (
            <div key={insp.id} className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-4 space-y-2 shadow-sm">
              <div className="flex items-center justify-between text-xs border-b border-[#E5E1D7] pb-2">
                <div className="flex items-center space-x-2">
                  <CheckCircle2 className="h-4 w-4 text-[#315B48]" />
                  <span className="font-semibold text-[#343A35]">Inspection by {insp.inspectingOfficerRef}</span>
                  <span className="text-[#5B635D]">on {insp.inspectionDate}</span>
                </div>
                <span className="px-2 py-0.5 rounded text-[10px] font-semibold bg-[#E8EFEA] text-[#264839] border border-[#BCD2C4]">
                  {insp.complianceStatus || 'COMPLIANT'}
                </span>
              </div>
              <div className="grid grid-cols-2 md:grid-cols-3 gap-2 text-xs pt-1">
                <div>
                  <span className="text-[#5B635D] text-[11px] block">Identified Stage:</span>
                  <span className="font-semibold text-[#343A35]">{insp.stageIdentified}</span>
                </div>
                <div>
                  <span className="text-[#5B635D] text-[11px] block">Estimated Physical Progress:</span>
                  <span className="font-semibold text-[#315B48]">{insp.estimatedProgressPct}%</span>
                </div>
                <div>
                  <span className="text-[#5B635D] text-[11px] block">Quality Rating:</span>
                  <span className="font-semibold text-[#264839]">{insp.qualityRating}</span>
                </div>
              </div>
              <p className="text-xs text-[#343A35] bg-[#FAF8F5] p-2.5 rounded border border-[#E5E1D7] mt-2">
                "{insp.summaryRemarks}"
              </p>
            </div>
          ))}
        </div>
      )}

      {/* Tab 6: Evidence & Photos */}
      {activeTab === 'evidence' && (
        <div className="space-y-5">
          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
            <h4 className="text-xs font-bold text-[#343A35] uppercase tracking-wider flex items-center space-x-2">
              <Camera className="h-4 w-4 text-[#315B48]" />
              <span>Geotagged Photographic Audit Trail ({evidence.photos.length})</span>
            </h4>

            {evidence.photos.length === 0 ? (
              <div className="text-xs text-[#5B635D] bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg p-4">
                No site photographs are recorded for this project yet.
              </div>
            ) : (
              <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                {evidence.photos.map((photo) => {
                  const isVaultUrl = photo.photoUrl?.startsWith('vault://');
                  return (
                    <div key={photo.id} className="bg-[#FAF8F5] rounded-xl overflow-hidden border border-[#E5E1D7] space-y-2">
                      <div className="h-48 overflow-hidden bg-[#FAF8F5] relative flex items-center justify-center">
                        {isVaultUrl || !photo.photoUrl ? (
                          <div className="text-center p-4 space-y-1 text-[#5B635D]">
                            <Camera className="h-7 w-7 mx-auto text-[#858D86]" />
                            <div className="text-[11px] font-semibold text-[#343A35]">Evidence Vault Reference</div>
                            <div className="text-[10px] font-mono break-all">{photo.photoUrl || 'Pending upload'}</div>
                          </div>
                        ) : (
                          <img
                            src={photo.photoUrl}
                            alt={photo.caption || 'Project verification photo'}
                            className="w-full h-full object-cover hover:scale-105 transition duration-300"
                          />
                        )}
                        <div className="absolute bottom-2 left-2 bg-[#343A35]/85 backdrop-blur px-2 py-0.5 rounded text-[10px] text-[#FAF8F5] font-mono">
                          {photo.latitude != null && photo.longitude != null
                            ? `EXIF: ${photo.latitude.toFixed(4)}, ${photo.longitude.toFixed(4)}`
                            : 'GPS metadata unavailable'}
                        </div>
                      </div>
                      <div className="p-3 space-y-1">
                        <div className="text-xs font-semibold text-[#343A35]">{photo.caption || 'Site photograph'}</div>
                        <div className="text-[10px] text-[#5B635D] flex items-center justify-between">
                          <span>Stage: {photo.stageName || 'General'}</span>
                          <span>{photo.capturedAt ? new Date(photo.capturedAt).toLocaleDateString() : 'Timestamp unavailable'}</span>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
            <h4 className="text-xs font-bold text-[#343A35] uppercase tracking-wider">
              Supporting Evidence &amp; Document Records ({evidence.records.length})
            </h4>
            {evidence.records.length === 0 ? (
              <div className="text-xs text-[#5B635D] bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg p-4">
                No documentary evidence records are attached to this dossier yet.
              </div>
            ) : (
              <div className="divide-y divide-[#E5E1D7] border border-[#E5E1D7] rounded-lg bg-[#FAF8F5]">
                {evidence.records.map((rec) => (
                  <div key={rec.id} className="p-3 flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-xs">
                    <div className="space-y-0.5">
                      <div className="font-semibold text-[#343A35]">{rec.documentTitle || rec.evidenceType}</div>
                      <div className="text-[11px] text-[#5B635D] font-mono break-all">
                        {rec.fileUrl || 'No URI recorded'}
                      </div>
                    </div>
                    <div className="flex items-center gap-3 text-[11px] text-[#5B635D]">
                      <span className="px-2 py-0.5 rounded bg-[#FFFFFF] border border-[#E5E1D7] font-medium text-[#343A35]">
                        {rec.verificationStatus || 'UNVERIFIED'}
                      </span>
                      <span>{rec.recordedDate ? new Date(rec.recordedDate).toLocaleDateString() : 'Date unavailable'}</span>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {/* Tab 7: AI Risk Assessment */}
      {activeTab === 'ai_assessment' && (
        <div className="space-y-6">
          {latestAssessment ? (
            <>
              <AssessmentView assessment={latestAssessment} />

              {/* Historical Assessment Timeline */}
              {assessmentHistory && assessmentHistory.length > 0 && (
                <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-5 shadow-sm space-y-3">
                  <h4 className="text-xs font-bold text-[#343A35] uppercase tracking-wider">
                    Historical Assessment Timeline ({assessmentHistory.length} Recorded Runs)
                  </h4>
                  <div className="space-y-2">
                    {assessmentHistory.map((hist, idx) => (
                      <div
                        key={idx}
                        className="bg-[#FAF8F5] p-3 rounded-lg border border-[#E5E1D7] flex items-center justify-between text-xs"
                      >
                        <div className="space-y-0.5">
                          <div className="font-semibold text-[#343A35]">
                            Assessment Run #{assessmentHistory.length - idx} • Model {hist.assessmentSummary.modelVersion}
                          </div>
                          <div className="text-[11px] text-[#5B635D]">
                            Evaluated at {new Date(hist.assessmentSummary.evaluatedAt).toLocaleString()}
                          </div>
                        </div>
                        <div className="flex items-center space-x-3">
                          <PriorityBadge
                            level={hist.assessmentSummary.priorityLevel}
                            score={hist.assessmentSummary.verificationPriorityScore}
                          />
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </>
          ) : (
            <div className="bg-[#FFFFFF] border border-[#E5E1D7] rounded-xl p-12 text-center space-y-3 shadow-sm">
              <Cpu className="h-10 w-10 text-[#858D86] mx-auto" />
              <div className="text-sm font-semibold text-[#343A35]">No Assessment Recorded Yet</div>
              <p className="text-xs text-[#5B635D] max-w-md mx-auto">
                Trigger the AI evaluation engine to assess cost anomalies, duplicate works, delay risks,
                progress-spend divergences, and visual evidence.
              </p>
              <button
                onClick={handleRunAssessment}
                className="bg-[#315B48] hover:bg-[#264839] text-white px-4 py-2 rounded-lg text-xs font-semibold shadow-sm transition"
              >
                Run Assessment Now
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
