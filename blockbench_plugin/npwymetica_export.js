/**
 * Npwymetica Export – Blockbench plugin
 *
 * File → Export → Export for Npwymetica
 *
 * Exports a native .bbmodel with embedded Npwymetica metadata and the
 * primary texture as <id>.png. The current Java loader reads the first
 * Blockbench texture only and flattens outliner groups; the plugin warns
 * about those limitations instead of claiming they are supported.
 */
(function () {
    'use strict';

    var PLUGIN_ID = 'npwymetica_export';
    var PLUGIN_VERSION = '1.1.0';

    function safeId(value) {
        var id = String(value || 'cosmetic')
            .trim()
            .toLowerCase()
            .replace(/[^a-z0-9_-]+/g, '_')
            .replace(/^[_-]+|[_-]+$/g, '');
        return id || 'cosmetic';
    }

    function getProjectName() {
        return (Project && Project.name) ? Project.name : 'My Cosmetic';
    }

    function getTextures() {
        return (typeof Texture !== 'undefined' && Array.isArray(Texture.all))
            ? Texture.all.filter(function (texture) { return !!texture; })
            : [];
    }

    function getSelectedAnimationName() {
        if (typeof Animation !== 'undefined' && Animation.selected) {
            return Animation.selected.name || 'idle';
        }
        return 'idle';
    }

    function validateProject() {
        var errors = [];
        var warnings = [];
        var textures = getTextures();

        if (typeof Project === 'undefined' || !Project) {
            errors.push('No Blockbench project is open.');
            return { errors: errors, warnings: warnings };
        }

        if (!textures.length) {
            errors.push('The project has no texture. Add a PNG texture before exporting.');
        } else {
            if (textures.length > 1) {
                warnings.push(
                    'This Npwymetica loader version uses only the first texture. ' +
                    'Only the primary texture will be exported as the runtime texture.'
                );
            }
            if (!textures[0].canvas) {
                errors.push('The primary texture has no canvas and cannot be exported as PNG.');
            }
        }

        var elements = Array.isArray(Project.elements) ? Project.elements : [];
        if (!elements.length) {
            warnings.push('The project contains no cube elements.');
        }

        var invalidElements = elements.filter(function (element) {
            return element && element.type === 'cube' &&
                (!Array.isArray(element.from) || !Array.isArray(element.to) ||
                 element.from.length < 3 || element.to.length < 3);
        });
        if (invalidElements.length) {
            errors.push(invalidElements.length + ' cube(s) have invalid from/to coordinates.');
        }

        var groups = Array.isArray(Project.groups) ? Project.groups : [];
        if (groups.length) {
            warnings.push(
                'The current Java loader flattens Blockbench groups. Group hierarchy and ' +
                'bone pivots will not be preserved in-game yet.'
            );
        }

        return { errors: errors, warnings: warnings };
    }

    function showDialog() {
        var form = {
            id: {
                label: 'Cosmetic ID',
                type: 'text',
                value: safeId(getProjectName())
            },
            display_name: {
                label: 'Display name',
                type: 'text',
                value: getProjectName()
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
                value: getSelectedAnimationName()
            },
            glow: { label: 'Glow', type: 'checkbox', value: false },
            cull: { label: 'Cull backfaces', type: 'checkbox', value: false }
        };

        new Dialog({
            id: 'npwymetica_export_dialog',
            title: 'Export for Npwymetica',
            form: form,
            onConfirm: function (data) {
                doExport(data);
            }
        }).show();
    }

    function compileProject(meta, textureName) {
        var raw = Codecs.project.compile({ raw: true });
        var obj = (typeof raw === 'string') ? JSON.parse(raw) : raw;

        if (!obj || typeof obj !== 'object' || Array.isArray(obj)) {
            throw new Error('Blockbench returned an invalid project document.');
        }

        // Keep the native Blockbench structure intact. Only normalize the first
        // texture reference, because the current Npwymetica loader reads textures[0].
        if (Array.isArray(obj.textures) && obj.textures.length) {
            var first = obj.textures[0];
            if (first && typeof first === 'object') {
                first.name = textureName;
                first.path = textureName;
            }
        }

        obj.npwymetica = meta;
        return JSON.stringify(obj, null, 2);
    }

    function exportTexture(texture, name) {
        if (!texture || !texture.canvas) {
            throw new Error('Texture "' + name + '" is not exportable.');
        }

        Blockbench.export({
            type: 'PNG',
            extensions: ['png'],
            name: name.replace(/\.png$/i, ''),
            content: texture.canvas.toDataURL('image/png'),
            savetype: 'image'
        });
    }

    function findEmissiveTexture(textures) {
        for (var i = 0; i < textures.length; i++) {
            var name = String(textures[i].name || '').toLowerCase();
            if (/(^|[_ .-])(emissive|glow|e)([_ .-]|$)/.test(name) ||
                /_e(?:\.png)?$/.test(name)) {
                return textures[i];
            }
        }
        return null;
    }

    function doExport(data) {
        var validation = validateProject();

        if (validation.errors.length) {
            Blockbench.showMessageBox({
                title: 'Cannot export for Npwymetica',
                message: validation.errors.join('\n')
            });
            return;
        }

        if (validation.warnings.length) {
            var proceed = confirm(
                'Export warnings:\n\n' + validation.warnings.join('\n\n') +
                '\n\nContinue export?'
            );
            if (!proceed) return;
        }

        var id = safeId(data.id);
        var textureName = id + '.png';
        var textures = getTextures();
        var meta = {
            schemaVersion: 1,
            id: id,
            name: String(data.display_name || id).trim() || id,
            type: data.type || 'HAT',
            attachPoint: data.attachPoint || 'HEAD',
            defaultAnimation: String(data.defaultAnimation || '').trim() || undefined,
            defaultTransform: {
                offsetX: 0,
                offsetY: Number(data.offsetY) || 0,
                offsetZ: 0,
                rotX: 0,
                rotY: 0,
                rotZ: 0,
                scaleX: 1,
                scaleY: 1,
                scaleZ: 1
            },
            glow: !!data.glow,
            cull: !!data.cull,
            lodDistance: 48,
            lodSimplify: true
        };

        try {
            var bbmodel = compileProject(meta, textureName);

            Blockbench.export({
                type: 'Blockbench Model',
                extensions: ['bbmodel'],
                name: id,
                content: bbmodel,
                savetype: 'text'
            });

            // The current runtime loader resolves one primary texture by cosmetic ID.
            exportTexture(textures[0], id + '.png');

            var emissive = findEmissiveTexture(textures.slice(1));
            if (emissive) {
                exportTexture(emissive, id + '_e.png');
            }

            var message = 'Exported ' + id + '.bbmodel and ' + id + '.png.';
            if (emissive) message += ' Emissive texture: ' + id + '_e.png.';
            message += ' Copy the files into config/npwymetica/cosmetics/.';
            Blockbench.showQuickMessage('Npwymetica: ' + message, 5000);
        } catch (error) {
            console.error('[Npwymetica Export] Export failed:', error);
            Blockbench.showMessageBox({
                title: 'Npwymetica export failed',
                message: String(error && error.message ? error.message : error)
            });
        }
    }

    var exportAction = new Action('export_npwymetica', {
        name: 'Export for Npwymetica',
        description: 'Export a .bbmodel, primary PNG texture, and Npwymetica metadata',
        icon: 'fa-hat-wizard',
        category: 'file',
        condition: function () { return !!Project; },
        click: showDialog
    });

    Plugin.register(PLUGIN_ID, {
        title: 'Npwymetica Export',
        author: 'Npwymetica',
        description: 'Export Blockbench projects for the Npwymetica Minecraft cosmetics mod.',
        icon: 'fa-hat-wizard',
        version: PLUGIN_VERSION,
        variant: 'both',
        onload: function () {
            MenuBar.addAction(exportAction, 'file.export');
        },
        onunload: function () {
            exportAction.delete();
        }
    });
})();
