/**
 * Npwymetica Export – Blockbench plugin
 *
 * Cài: Blockbench → File → Plugins → Load plugin from file
 *      chọn file này (npwymetica_export.js)
 *
 * Thêm menu: File → Export → Export for Npwymetica
 * - Ghi metadata "npwymetica" vào project
 * - Save .bbmodel
 * - Export texture PNG cùng tên
 */
(function () {
    var codecId = 'npwymetica_export';

    var exportAction = new Action('export_npwymetica', {
        name: 'Export for Npwymetica',
        description: 'Save .bbmodel + PNG + npwymetica metadata for the Fabric cosmetics mod',
        icon: 'fa-hat-wizard',
        category: 'file',
        condition: () => Project,
        click: function () {
            showDialog();
        }
    });

    function showDialog() {
        var form = {
            id: {
                label: 'Cosmetic ID',
                type: 'text',
                value: (Project.name || 'cosmetic').replace(/\s+/g, '_').toLowerCase()
            },
            display_name: {
                label: 'Display name',
                type: 'text',
                value: Project.name || 'My Cosmetic'
            },
            type: {
                label: 'Type',
                type: 'select',
                options: {
                    HAT: 'HAT',
                    WINGS: 'WINGS',
                    BACK: 'BACK',
                    ACCESSORY: 'ACCESSORY',
                    OTHER: 'OTHER'
                },
                value: 'HAT'
            },
            attachPoint: {
                label: 'Attach point',
                type: 'select',
                options: {
                    HEAD: 'HEAD',
                    BODY: 'BODY',
                    LEFT_ARM: 'LEFT_ARM',
                    RIGHT_ARM: 'RIGHT_ARM',
                    LEFT_LEG: 'LEFT_LEG',
                    RIGHT_LEG: 'RIGHT_LEG',
                    CAPE: 'CAPE'
                },
                value: 'HEAD'
            },
            offsetY: {
                label: 'Default offset Y',
                type: 'number',
                value: 8
            },
            defaultAnimation: {
                label: 'Default animation',
                type: 'text',
                value: (typeof Animation !== 'undefined' && Animation.selected) ? Animation.selected.name : 'idle'
            },
            glow: { label: 'Glow', type: 'checkbox', value: false },
            cull: { label: 'Cull backfaces', type: 'checkbox', value: false }
        };

        var dialog = new Dialog({
            id: 'npwymetica_export_dialog',
            title: 'Export for Npwymetica',
            form: form,
            onConfirm: function (data) {
                doExport(data);
            }
        });
        dialog.show();
    }

    function doExport(data) {
        // Inject / update npwymetica meta on the project model
        if (!Project.npwymetica) Project.npwymetica = {};
        var meta = {
            id: data.id || 'cosmetic',
            name: data.display_name || data.id,
            type: data.type || 'HAT',
            attachPoint: data.attachPoint || 'HEAD',
            defaultAnimation: data.defaultAnimation || undefined,
            defaultTransform: {
                offsetX: 0,
                offsetY: Number(data.offsetY) || 0,
                offsetZ: 0,
                rotX: 0, rotY: 0, rotZ: 0,
                scaleX: 1, scaleY: 1, scaleZ: 1
            },
            glow: !!data.glow,
            cull: !!data.cull,
            lodDistance: 48,
            lodSimplify: true
        };
        Project.npwymetica = meta;

        // Blockbench project JSON includes custom properties if we put them on Model
        // Prefer writing into the saved bbmodel via codec compile patch
        var modelName = meta.id;

        // Save bbmodel with meta embedded
        var bbpath = Blockbench.export({
            type: 'bbmodel',
            extensions: ['bbmodel'],
            name: modelName,
            content: buildBbmodelWithMeta(meta),
            savetype: 'text'
        });

        // Export first texture as PNG
        if (Texture.all && Texture.all.length > 0) {
            var tex = Texture.getDefault() || Texture.all[0];
            if (tex && tex.canvas) {
                Blockbench.export({
                    type: 'PNG',
                    extensions: ['png'],
                    name: modelName,
                    content: tex.canvas.toDataURL('image/png'),
                    savetype: 'image'
                });
            }
        }

        // Optional emissive: if a texture named *_e / *emissive exists, export it too
        Texture.all.forEach(function (tex) {
            var n = (tex.name || '').toLowerCase();
            if (n.indexOf('emissive') >= 0 || n.indexOf('_e') >= 0 || n.indexOf('glow') >= 0) {
                if (tex.canvas) {
                    var outName = modelName + '_e';
                    Blockbench.export({
                        type: 'PNG',
                        extensions: ['png'],
                        name: outName,
                        content: tex.canvas.toDataURL('image/png'),
                        savetype: 'image'
                    });
                }
            }
        });

        Blockbench.showQuickMessage('Npwymetica: exported ' + modelName + '.bbmodel + PNG → copy to config/npwymetica/cosmetics/', 3000);
    }

    function buildBbmodelWithMeta(meta) {
        // Use official codec compile then inject key
        var raw;
        try {
            raw = Codecs.project.compile({ raw: true });
        } catch (e) {
            raw = Codecs.project.compile();
        }
        var obj;
        if (typeof raw === 'string') {
            obj = JSON.parse(raw);
        } else {
            obj = raw;
        }
        obj.npwymetica = meta;
        return JSON.stringify(obj);
    }

    Plugin.register('npwymetica_export', {
        title: 'Npwymetica Export',
        author: 'Npwymetica',
        description: 'Export Blockbench projects for the Npwymetica Minecraft cosmetics mod (.bbmodel + PNG + metadata).',
        icon: 'fa-hat-wizard',
        version: '1.0.0',
        variant: 'both',
        onload: function () {
            MenuBar.addAction(exportAction, 'file.export');
        },
        onunload: function () {
            exportAction.delete();
        }
    });
})();
