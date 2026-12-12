package com.pixlabs.archi.enterprisetoolkit.model;

/**
 * The items of the Set access channel submenu: one per value in access-channel.json, the
 * selection's current value marked, then Clear.
 */
public class AccessChannelMenuItems extends StatusMenuItems {

    static final String COMMAND = "com.pixlabs.archi.enterprisetoolkit.setAccessChannel";

    @Override
    protected StatusProperty property() {
        return StatusProperty.accessChannel();
    }

    @Override
    protected String command() {
        return COMMAND;
    }

    @Override
    protected String valueParameter() {
        return SetAccessChannelHandler.VALUE_PARAMETER;
    }
}
