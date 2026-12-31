package com.finflow.archfixture.organization.application;

import com.finflow.archfixture.iam.infrastructure.IamAdapter;

/** Deliberate violation: reaches into another module's internals and closes a cycle. */
public class OrganizationFacade {

    public IamAdapter adapter;
}
