package com.kovospace.newtablinks.group.models;

import java.util.UUID;

import com.kovospace.newtablinks.common.models.AbstractAuditableEntity;
import com.kovospace.newtablinks.environment.models.EnvironmentEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A titled box of links inside an environment.
 *
 * <p>A group holds links directly and may additionally organise some of them into subgroups.</p>
 *
 * @since 0.0.1
 */
@Entity
@Table(name = "link_group")
public class GroupEntity extends AbstractAuditableEntity {

    /**
     * Environment this group is displayed in.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "environment_id", nullable = false)
    private EnvironmentEntity environment;

    /**
     * Title shown on the group header.
     */
    @Column(name = "name", nullable = false, length = 120)
    private String name;

    /**
     * Free text describing the group, or {@code null} when the user wrote none.
     */
    @Column(name = "description", length = 500)
    private String description;

    /**
     * Zero based position among the environment's groups, ascending.
     */
    @Column(name = "position", nullable = false)
    private int position;

    /**
     * Shared by the copies of a group shown on every workspace of its profile, or {@code null}
     * when the group is not mirrored.
     *
     * <p>The copies are ordinary groups, one per workspace; the extension keeps their content
     * alike and only needs the account to remember which rows belong together. Not a
     * constructor argument, for the reason {@code LinkEntity} gives for its favourite flag.</p>
     */
    @Column(name = "mirror_id")
    private UUID mirrorId;

    /**
     * Required by JPA.
     */
    protected GroupEntity() {
    }

    /**
     * Creates a group.
     *
     * @param environment environment the group is displayed in
     * @param name        title shown on the group header
     * @param description free text describing the group, may be {@code null}
     * @param position    zero based position among the environment's groups
     */
    public GroupEntity(
            final EnvironmentEntity environment,
            final String name,
            final String description,
            final int position) {

        this.environment = environment;
        this.name = name;
        this.description = description;
        this.position = position;
    }

    /**
     * Returns the environment this group belongs to.
     *
     * @return the environment
     */
    public EnvironmentEntity getEnvironment() {
        return environment;
    }

    /**
     * Moves the group into another environment.
     *
     * @param environment the environment to display the group in
     */
    public void setEnvironment(final EnvironmentEntity environment) {
        this.environment = environment;
    }

    /**
     * Returns the free text describing the group.
     *
     * @return the description, or {@code null} when the user wrote none
     */
    public String getDescription() {
        return description;
    }

    /**
     * Replaces the free text describing the group.
     *
     * @param description the description to set, may be {@code null}
     */
    public void setDescription(final String description) {
        this.description = description;
    }

    /**
     * Returns the title shown on the group header.
     *
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Replaces the title shown on the group header.
     *
     * @param name the name to set
     */
    public void setName(final String name) {
        this.name = name;
    }

    /**
     * Returns the position among the environment's groups.
     *
     * @return the zero based position
     */
    public int getPosition() {
        return position;
    }

    /**
     * Replaces the position among the environment's groups.
     *
     * @param position the zero based position to set
     */
    public void setPosition(final int position) {
        this.position = position;
    }

    /**
     * Returns the identifier shared by the copies of this group shown on every workspace.
     *
     * @return the mirror identifier, {@code null} when the group is not mirrored
     * @since 0.0.21
     */
    public UUID getMirrorId() {
        return mirrorId;
    }

    /**
     * Sets the identifier shared by the copies of this group shown on every workspace.
     *
     * @param mirrorId the mirror identifier, {@code null} to make the group an ordinary one
     * @since 0.0.21
     */
    public void setMirrorId(final UUID mirrorId) {
        this.mirrorId = mirrorId;
    }
}
