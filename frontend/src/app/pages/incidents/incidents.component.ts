import { CommonModule } from '@angular/common';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { ProjectContext } from '../../core/project-context.service';
import { Deployment, Incident, IncidentActivity, ProjectMember } from '../../core/models';

@Component({
  selector: 'app-incidents',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <section class="page">
      <header class="page-header">
        <div>
          <h1>Incidents</h1>
          <p *ngIf="projectContext.selected() as project">Incident tracking for <strong>{{ project.name }}</strong>.</p>
        </div>
        <div class="page-actions" *ngIf="canWriteProject() && projectContext.selected()">
          <button type="button" class="btn btn-primary" (click)="showForm.set(!showForm())">
            {{ showForm() ? 'Cancel' : 'Report incident' }}
          </button>
        </div>
      </header>

      <div class="empty-state" *ngIf="!projectContext.selected()">Select or create a project first.</div>

      <ng-container *ngIf="projectContext.selected()">
        <div class="card" *ngIf="showForm()">
          <h3>Report an incident</h3>
          <form (ngSubmit)="submit()" #form="ngForm">
            <div class="form-grid two-col">
              <label class="field">
                <span>Title</span>
                <input type="text" [(ngModel)]="title" name="title" required />
              </label>
              <label class="field">
                <span>Severity</span>
                <select [(ngModel)]="severity" name="severity" required>
                  <option value="LOW">LOW</option>
                  <option value="MEDIUM">MEDIUM</option>
                  <option value="HIGH">HIGH</option>
                  <option value="CRITICAL">CRITICAL</option>
                </select>
              </label>
            </div>
            <label class="field" style="margin-top:14px;">
              <span>Description</span>
              <textarea [(ngModel)]="description" name="description"></textarea>
            </label>
            <div class="row" style="margin-top:16px;">
              <button type="submit" class="btn btn-primary" [disabled]="!form.valid || submitting()">Create incident</button>
            </div>
            <p class="error-state" *ngIf="submitError()">{{ submitError() }}</p>
          </form>
        </div>

        <div class="table-wrap card" *ngIf="incidents().length; else empty">
          <table class="data">
            <thead><tr><th>Title</th><th>Severity</th><th>Status</th><th>Assignee</th><th>Root cause</th><th>Detected</th><th></th></tr></thead>
            <tbody>
              @for (i of incidents(); track i.id) {
                <tr>
                  <td><strong>{{ i.title }}</strong><div class="muted" style="font-size:.8rem;">{{ i.serviceName || '—' }}</div></td>
                  <td><span class="badge" [class]="'badge-' + i.severity.toLowerCase()">{{ i.severity }}</span></td>
                  <td>
                    <select
                      *ngIf="canWriteProject(); else statusBadge"
                      [ngModel]="i.status"
                      (ngModelChange)="updateStatus(i, $event)"
                      [name]="'status-' + i.id"
                    >
                      <option value="OPEN">OPEN</option>
                      <option value="INVESTIGATING">INVESTIGATING</option>
                      <option value="RESOLVED">RESOLVED</option>
                    </select>
                    <ng-template #statusBadge><span class="badge" [class]="'badge-' + i.status.toLowerCase()">{{ i.status }}</span></ng-template>
                  </td>
                  <td class="muted">{{ i.assigneeEmail || 'Unassigned' }}</td>
                  <td class="muted" style="max-width:260px;">{{ i.rootCause || '—' }}</td>
                  <td class="muted">{{ i.detectedAt | date: 'short' }}</td>
                  <td>
                    <button type="button" class="btn btn-sm" (click)="toggleDetails(i)">
                      {{ expandedIncidentId() === i.id ? 'Hide details' : 'Details & activity' }}
                    </button>
                    <button type="button" class="btn btn-sm" *ngIf="canWriteProject()" [disabled]="analyzing() === i.id" (click)="analyze(i)">
                      {{ analyzing() === i.id ? 'Analyzing…' : 'Analyze' }}
                    </button>
                  </td>
                </tr>
                <tr *ngIf="expandedIncidentId() === i.id">
                  <td colspan="7">
                    <div class="stack">
                      <div *ngIf="canWriteProject()" class="row" style="gap:10px;align-items:center;">
                        <strong>Assignee</strong>
                        <select
                          [ngModel]="i.assigneeUserId"
                          (ngModelChange)="assign(i, $event)"
                          [name]="'assignee-' + i.id"
                        >
                          <option [ngValue]="null">Unassigned</option>
                          @for (member of assignableMembers(); track member.userId) {
                            <option [ngValue]="member.userId">{{ member.firstName }} {{ member.lastName }} ({{ member.email }})</option>
                          }
                        </select>
                      </div>
                      <div>
                        <strong>Related deployments</strong>
                        <p class="muted" *ngIf="loadingCorrelations() === i.id">Checking deployments from the 24 hours before this incident…</p>
                        <p class="error-state" *ngIf="correlationErrors()[i.id]">{{ correlationErrors()[i.id] }}</p>
                        <div class="stack" *ngIf="correlatedDeployments()[i.id] as deployments">
                          <p class="muted" *ngIf="!deployments.length">No deployments found in the preceding 24-hour window.</p>
                          @for (deployment of deployments; track deployment.id) {
                            <div>
                              <strong>{{ deployment.version }}</strong>
                              <span class="muted"> · {{ deployment.status }} · {{ deployment.environment }} ·
                                {{ deployment.finishedAt || deployment.startedAt || deployment.createdAt | date: 'short' }}
                              </span>
                              <span class="muted" *ngIf="deployment.commitHash"> · {{ deployment.commitHash }}</span>
                            </div>
                          }
                        </div>
                      </div>
                      <div>
                        <strong>Activity timeline</strong>
                        <p class="muted" *ngIf="loadingActivity() === i.id">Loading incident history…</p>
                        <p class="error-state" *ngIf="activityErrors()[i.id]">{{ activityErrors()[i.id] }}</p>
                        <div class="stack" *ngIf="activities()[i.id] as events">
                          <p class="muted" *ngIf="!events.length">No activity recorded yet.</p>
                          @for (event of events; track event.id) {
                            <div class="activity-entry">
                              <strong>{{ activityLabel(event) }}</strong>
                              <span class="muted"> · {{ event.actorEmail || 'System' }} · {{ event.createdAt | date:'short' }}</span>
                              <p *ngIf="event.comment">{{ event.comment }}</p>
                              <p class="muted" *ngIf="event.fromStatus || event.toStatus">{{ event.fromStatus || '—' }} → {{ event.toStatus || '—' }}</p>
                            </div>
                          }
                        </div>
                        <form *ngIf="canWriteProject()" (ngSubmit)="addComment(i)" class="row" style="margin-top:12px;gap:8px;">
                          <input
                            type="text"
                            [(ngModel)]="commentDraft"
                            [name]="'comment-' + i.id"
                            maxlength="5000"
                            required
                            placeholder="Add an update or investigation note…"
                            style="flex:1;min-width:220px;"
                          />
                          <button class="btn btn-primary btn-sm" type="submit" [disabled]="!commentDraft.trim() || commentSubmitting() === i.id">
                            {{ commentSubmitting() === i.id ? 'Posting…' : 'Add comment' }}
                          </button>
                        </form>
                        <p class="error-state" *ngIf="commentErrors()[i.id]">{{ commentErrors()[i.id] }}</p>
                      </div>
                    </div>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <ng-template #empty>
          <div class="empty-state" *ngIf="loaded()">No incidents recorded for this project.</div>
        </ng-template>
      </ng-container>
    </section>
  `,
})
export class IncidentsComponent {
  readonly projectContext = inject(ProjectContext);
  readonly auth = inject(AuthService);
  private readonly api = inject(ApiService);

  readonly incidents = signal<Incident[]>([]);
  readonly loaded = signal(false);
  readonly showForm = signal(false);
  readonly submitting = signal(false);
  readonly submitError = signal<string | null>(null);
  readonly analyzing = signal<number | null>(null);
  readonly expandedIncidentId = signal<number | null>(null);
  readonly loadingCorrelations = signal<number | null>(null);
  readonly correlatedDeployments = signal<Record<number, Deployment[]>>({});
  readonly correlationErrors = signal<Record<number, string>>({});
  readonly projectMembers = signal<ProjectMember[]>([]);
  readonly activities = signal<Record<number, IncidentActivity[]>>({});
  readonly loadingActivity = signal<number | null>(null);
  readonly activityErrors = signal<Record<number, string>>({});
  readonly commentErrors = signal<Record<number, string>>({});
  readonly commentSubmitting = signal<number | null>(null);
  readonly canWriteProject = computed(() => {
    if (this.auth.user()?.role === 'ADMIN') return true;
    const userId = this.auth.user()?.id;
    return userId !== undefined && this.projectMembers().some(
      (member) => member.userId === userId && (member.role === 'OWNER' || member.role === 'DEVELOPER')
    );
  });
  readonly assignableMembers = computed(() => this.projectMembers().filter(
    (member) => member.role === 'OWNER' || member.role === 'DEVELOPER'
  ));

  title = '';
  severity = 'MEDIUM';
  description = '';
  commentDraft = '';

  constructor() {
    effect(() => {
      const projectId = this.projectContext.selectedId();
      if (!projectId) {
        this.incidents.set([]);
        this.projectMembers.set([]);
        this.expandedIncidentId.set(null);
        this.loadingCorrelations.set(null);
        this.loadingActivity.set(null);
        this.correlatedDeployments.set({});
        this.correlationErrors.set({});
        this.activities.set({});
        this.activityErrors.set({});
        return;
      }
      this.api.projectMembers(projectId).subscribe({
        next: (members) => this.projectMembers.set(members),
        error: () => this.projectMembers.set([]),
      });
      this.reload(projectId);
    });
  }

  toggleDetails(incident: Incident): void {
    if (this.expandedIncidentId() === incident.id) {
      this.expandedIncidentId.set(null);
      return;
    }
    this.expandedIncidentId.set(incident.id);
    this.commentDraft = '';
    this.loadCorrelations(incident);
    this.loadActivity(incident.id);
  }

  private loadCorrelations(incident: Incident): void {
    if (Object.prototype.hasOwnProperty.call(this.correlatedDeployments(), incident.id)) return;
    this.loadingCorrelations.set(incident.id);
    this.api.correlatedDeployments(incident.id).subscribe({
      next: (response) => {
        this.correlatedDeployments.update((all) => ({ ...all, [incident.id]: response.deployments }));
        if (this.loadingCorrelations() === incident.id) this.loadingCorrelations.set(null);
      },
      error: (err) => {
        this.correlationErrors.update((all) => ({ ...all, [incident.id]: err?.error?.message ?? 'Failed to load related deployments.' }));
        if (this.loadingCorrelations() === incident.id) this.loadingCorrelations.set(null);
      },
    });
  }

  private loadActivity(incidentId: number): void {
    this.loadingActivity.set(incidentId);
    this.api.incidentActivity(incidentId).subscribe({
      next: (events) => {
        this.activities.update((all) => ({ ...all, [incidentId]: events }));
        if (this.loadingActivity() === incidentId) this.loadingActivity.set(null);
      },
      error: (err) => {
        this.activityErrors.update((all) => ({ ...all, [incidentId]: err?.error?.message ?? 'Failed to load activity.' }));
        if (this.loadingActivity() === incidentId) this.loadingActivity.set(null);
      },
    });
  }

  activityLabel(event: IncidentActivity): string {
    switch (event.activityType) {
      case 'CREATED': return 'Incident created';
      case 'STATUS_CHANGED': return 'Status changed';
      case 'ASSIGNED': return 'Assignee updated';
      case 'UNASSIGNED': return 'Incident unassigned';
      case 'COMMENT': return 'Comment';
      case 'AI_ANALYSIS': return 'AI analysis completed';
      default: return event.activityType;
    }
  }

  assign(incident: Incident, userId: number | null): void {
    const request = userId === null
      ? this.api.unassignIncident(incident.id)
      : this.api.assignIncident(incident.id, userId);
    request.subscribe({
      next: (updated) => this.replaceIncident(updated),
      error: (err) => this.commentErrors.update((all) => ({ ...all, [incident.id]: err?.error?.message ?? 'Could not update assignee.' })),
    });
  }

  addComment(incident: Incident): void {
    const comment = this.commentDraft.trim();
    if (!comment) return;
    this.commentSubmitting.set(incident.id);
    this.api.addIncidentComment(incident.id, comment).subscribe({
      next: (event) => {
        this.activities.update((all) => ({ ...all, [incident.id]: [...(all[incident.id] ?? []), event] }));
        this.commentDraft = '';
        this.commentErrors.update((all) => ({ ...all, [incident.id]: '' }));
        this.commentSubmitting.set(null);
      },
      error: (err) => {
        this.commentErrors.update((all) => ({ ...all, [incident.id]: err?.error?.message ?? 'Could not add comment.' }));
        this.commentSubmitting.set(null);
      },
    });
  }

  private reload(projectId: number): void {
    this.api.incidents(projectId).subscribe({
      next: (page) => {
        this.incidents.set(page.content);
        this.loaded.set(true);
      },
      error: () => this.loaded.set(true),
    });
  }

  submit(): void {
    const projectId = this.projectContext.selectedId();
    if (!projectId) return;
    this.submitting.set(true);
    this.submitError.set(null);
    this.api.createIncident({ projectId, title: this.title, severity: this.severity, description: this.description || undefined }).subscribe({
      next: () => {
        this.submitting.set(false);
        this.showForm.set(false);
        this.title = '';
        this.description = '';
        this.reload(projectId);
      },
      error: (err) => {
        this.submitting.set(false);
        this.submitError.set(err?.error?.message ?? 'Failed to create incident.');
      },
    });
  }

  private replaceIncident(updated: Incident): void {
    this.incidents.update((list) => list.map((incident) => incident.id === updated.id ? updated : incident));
    this.loadActivity(updated.id);
  }

  updateStatus(incident: Incident, status: string): void {
    this.api.updateIncidentStatus(incident.id, status).subscribe({
      next: (updated) => this.replaceIncident(updated),
    });
  }

  analyze(incident: Incident): void {
    this.analyzing.set(incident.id);
    this.api.analyzeIncident(incident.id).subscribe({
      next: (updated) => {
        this.analyzing.set(null);
        this.replaceIncident(updated);
      },
      error: () => this.analyzing.set(null),
    });
  }
}
