import AceEditor from 'react-ace';
import 'ace-builds/src-noconflict/mode-json';
import 'ace-builds/src-noconflict/theme-github';
import Checkbox from '@mui/material/Checkbox';
import FormControlLabel from '@mui/material/FormControlLabel';
import MenuItem from '@mui/material/MenuItem';
import TextField from '@mui/material/TextField';
import { MatIcon } from '../shared/mat-icon/MatIcon';
import { IconPicker } from '../shared/icon-picker/IconPicker';
import { IllustrationPicker } from '../shared/illustrations/IllustrationPicker';
import { DataSourcePicker } from '../shared/data-source-picker/DataSourcePicker';
import { MarkdownEditor } from './markdown-editor/MarkdownEditor';
import type { IProperty } from '../gadgets/common/gadget-common/gadget-base/gadget.model';
import type { IPropertyOption } from './property.model';

/**
 * Ported from armature-ui's DynamicFormPropertyComponent — the
 * @switch (property.controlType) template that renders one form field.
 * Angular's ReactiveFormsModule [formControlName] binding is replaced with
 * a plain controlled value + onChange, owned by DynamicForm's `values`
 * state (see DynamicForm.tsx).
 *
 * dropdown-ms/upload/date render a functional but simplified control
 * (plain multi-select / file input / date input); no library.json entry
 * uses those control types today.
 */
/**
 * Look prototype: the settings in a reader's words. The library's labels name chart parts the way a charting library does
 * ("Show X Axis Label", "Chart Data (JSON)"); these say what a person sees on the card.
 */
const PLAIN_LABELS: Readonly<Record<string, string>> = {
  subtitle: 'Subtitle (optional)',
  dataSource: 'Data from',
  'section-chart-props': 'What the chart shows',
  chartLegend: 'A key for the colors',
  chartLegendTitle: 'Key heading',
  chartShowXAxis: 'Names along the bottom',
  chartShowXAxisLabel: 'A name for the bottom',
  chartXAxisLabel: 'Bottom name',
  chartShowYAxis: 'Scale down the side',
  chartShowYAxisLabel: 'A name for the side',
  chartYAxisLabel: 'Side name',
  chartGradient: 'Fade the color',
  chartRoundEdges: 'Rounded corners',
  chartShowDataLabel: 'Numbers on the chart',
  chartTimeline: 'Time slider underneath',
  chartAnimations: 'Animate as it loads',
  chartShowLabels: 'Names on the slices',
  chartDoughnut: 'Doughnut shape',
  chartExplodeSlices: 'Space between slices',
  'section-table-props': 'What the table shows',
  tableColumns: 'Columns to show (leave empty for all)',
  maxRows: 'Most rows to show (0 for all)',
  showStriped: 'Shade every other row',
  showDense: 'Compact rows',
  showRowNumbers: 'Number the rows',
  chartData: 'Values typed in',
  tableData: 'Rows typed in',
  'section-card': 'Card',
};

export function DynamicFormProperty({
  property: given,
  value,
  onChange,
  gadgetType,
}: {
  property: IProperty;
  value: any;
  onChange: (value: any) => void;
  gadgetType: string;
}) {
  const property: IProperty = { ...given, label: PLAIN_LABELS[given.key] ?? given.label };
  const options = (property.options as unknown as IPropertyOption[]) ?? [];

  switch (property.controlType) {
    case 'textbox':
      return (
        <TextField
          fullWidth
          size="small"
          label={property.label}
          required={property.required}
          value={value ?? ''}
          onChange={(e) => onChange(e.target.value)}
        />
      );

    case 'hidden':
      return <input type="hidden" value={value ?? ''} onChange={() => {}} />;

    case 'number':
      return (
        <TextField
          fullWidth
          size="small"
          type="number"
          label={property.label}
          required={property.required}
          value={value ?? ''}
          onChange={(e) => onChange(e.target.value === '' ? '' : Number(e.target.value))}
        />
      );

    case 'dropdown':
      return (
        <TextField
          select
          fullWidth
          size="small"
          label={property.label}
          value={value ?? ''}
          onChange={(e) => onChange(e.target.value)}
        >
          {options.map((opt) => (
            <MenuItem key={opt.key} value={opt.key}>
              {opt.value}
            </MenuItem>
          ))}
        </TextField>
      );

    case 'dropdown-ms':
      return (
        <TextField
          select
          fullWidth
          size="small"
          label={property.label}
          slotProps={{ select: { multiple: true } }}
          value={Array.isArray(value) ? value : []}
          onChange={(e) => onChange(e.target.value)}
        >
          {options.map((opt) => (
            <MenuItem key={opt.key} value={opt.key}>
              {opt.value}
            </MenuItem>
          ))}
        </TextField>
      );

    case 'upload':
      return (
        <div className="upload-field">
          <div className="upload-icon">
            <MatIcon>cloud_upload</MatIcon>
          </div>
          <div className="main-text">
            Drag Photos Here or
            <input
              type="file"
              multiple
              onChange={(e) => {
                const files = e.target.files;
                if (!files) return;
                onChange(Array.from(files).map((f) => f.name).join(', '));
              }}
            />
          </div>
        </div>
      );

    case 'date':
      return (
        <TextField
          fullWidth
          size="small"
          type="date"
          label={property.label}
          required={property.required}
          value={value ?? ''}
          onChange={(e) => onChange(e.target.value)}
          slotProps={{ inputLabel: { shrink: true } }}
        />
      );

    case 'textarea':
      return (
        <TextField
          fullWidth
          multiline
          minRows={6}
          label={property.label}
          required={property.required}
          value={value ?? ''}
          onChange={(e) => onChange(e.target.value)}
        />
      );

    case 'markdown':
      return (
        <div className="markdown-editor-container">
          <label>{property.label}</label>
          <MarkdownEditor value={value} onChange={onChange} />
        </div>
      );

    case 'ace-editor':
      return (
        <div className="ace-editor-container">
          <label>{property.label}</label>
          <AceEditor
            mode="json"
            theme="github"
            width="100%"
            height="220px"
            value={typeof value === 'string' ? value : JSON.stringify(value ?? {}, null, 2)}
            onChange={(next) => onChange(next)}
            setOptions={{ useWorker: false }}
          />
        </div>
      );

    case 'json-forms':
      // The original wired @jsonforms/angular here; the React binding is
      // @jsonforms/react + @jsonforms/material-renderers (both already a
      // project dependency) — left as a raw JSON editor for now, same as
      // ace-editor above, pending a dedicated JsonFormsEditor port.
      return (
        <div className="json-forms-container">
          <label>{property.label}</label>
          <AceEditor
            mode="json"
            theme="github"
            width="100%"
            height="220px"
            value={typeof value === 'string' ? value : JSON.stringify(value ?? {}, null, 2)}
            onChange={(next) => onChange(next)}
            setOptions={{ useWorker: false }}
          />
        </div>
      );

    case 'section':
      return <div className="section-header">{property.label}</div>;

    case 'checkbox':
      return (
        <FormControlLabel
          control={<Checkbox checked={value === true || value === 'true'} onChange={(e) => onChange(e.target.checked)} />}
          label={property.label}
        />
      );

    case 'icon-picker':
      return (
        <div className="icon-picker-field">
          <label>{property.label}</label>
          <IconPicker value={value} onChange={onChange} />
        </div>
      );

    case 'illustration-picker':
      return (
        <div className="illustration-picker-field">
          <label>{property.label}</label>
          <IllustrationPicker value={value} onChange={onChange} />
        </div>
      );

    case 'endpoint-picker':
      return (
        <div className="endpoint-picker-field">
          <label>{property.label}</label>
          <DataSourcePicker value={value} onChange={onChange} gadgetType={gadgetType} />
        </div>
      );

    default:
      return null;
  }
}
