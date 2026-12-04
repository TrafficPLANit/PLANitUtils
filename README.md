# PLANitUtils

![Master Branch](https://github.com/TrafficPLANit/PLANitUtils/actions/workflows/maven_master.yml/badge.svg?branch=master)
![Develop Branch](https://github.com/TrafficPLANit/PLANitUtils/actions/workflows/maven_develop.yml/badge.svg?branch=develop)

Utilities for PLANit and interfaces that allow one to provide custom implementations of network entities other than
the ones available in the PLANit (core) project.

For more information on PLANit such as the user the manual, licensing, installation, getting started, reference
documentation, and more, please visit [www.goPLANit.org](http://www.goplanit.org)

## Coordinate order

PLANit holds every coordinate easting or longitude first, then northing or latitude, whatever axis order the EPSG
registry defines for its code. Every coordinate reference system PLANit makes from a code, such as the `srsname` of a
PLANit XML file or the `destinationCrs` of a settings file, is made that way
(`PlanitCrsUtils#createCoordinateReferenceSystem`), and every file PLANit writes gives its coordinates that way.

For example, in `EPSG:4326` (WGS84) the coordinate `150.512796 -34.900145` is longitude 150.51, latitude -34.90, near
Sydney, although the EPSG registry gives `EPSG:4326` latitude first. A projected system whose registry order is
northing first, such as the German grid `EPSG:31468`, is easting first too.

This is the order of WKT, Shapefile, GeoJSON, PostGIS and JTS, whose geometries PLANit holds. One order for memory,
files, distances and transforms means a coordinate is never swapped between them; read latitude first, the longitude
150 of a place near Sydney would be out of range.

## Development

### Maven build

PLANit utils has the following PLANit specific dependencies (See pom.xml):

* planit-parentpom

Dependencies will be automatically downloaded from the PLANit website,
(www.repository.goplanit.org)[http://repository.goplanit.org], or alternatively can be checked-out locally for local
development. The shared PLANit Maven configuration can be found in planit-parent-pom which is defined as the parent
pom of each PLANit repository.

### Maven deploy

Distribution management is setup via the parent pom such that Maven deploys this project to the PLANit online
repository (also specified in the parent pom). To enable deployment ensure that you setup your credentials correctly in
your settings.xml as otherwise the deployment will fail.

### Git Branching model

We adopt GitFlow as per https://nvie.com/posts/a-successful-git-branching-model/
