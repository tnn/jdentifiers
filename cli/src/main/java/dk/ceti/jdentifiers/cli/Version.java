package dk.ceti.jdentifiers.cli;

import picocli.CommandLine.IVersionProvider;

final class Version implements IVersionProvider {

    @Override
    public String[] getVersion() {
        String version = Version.class.getPackage().getImplementationVersion();
        return new String[] {"jdentifiers " + (version == null ? "unknown" : version)};
    }
}
