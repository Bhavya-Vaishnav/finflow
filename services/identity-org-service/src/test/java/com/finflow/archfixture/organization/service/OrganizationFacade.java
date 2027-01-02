package com.finflow.archfixture.organization.service;

import com.finflow.archfixture.iam.adapter.IamAdapter;

/** Deliberate violation: reaches into another module's internals and closes a cycle. */
public class OrganizationFacade {

    public IamAdapter adapter;
}
